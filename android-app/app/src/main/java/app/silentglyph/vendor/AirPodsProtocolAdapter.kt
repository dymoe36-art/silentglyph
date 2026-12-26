package app.silentglyph.vendor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.VendorBatteryState

/**
 * Decodes real Apple Continuity Proximity Pairing BLE advertisements (Company ID 0x004C,
 * type 0x07) to read AirPods Left / Right / Case battery & charging flags without root.
 *
 * Hardware ANC/Transparency switching on Android is locked behind Apple's private AAP
 * L2CAP channel (0x1001), so setAncMode honestly informs the user to use stem press
 * while SILENT(0) applies Open-Fit Anti-Leak DSP.
 */
class AirPodsProtocolAdapter : VendorProtocolAdapter {
    override val vendor: HeadsetVendor = HeadsetVendor.AIRPODS

    private val timeoutHandler = Handler(Looper.getMainLooper())
    private val stopScan = Runnable { stopTelemetry() }
    private var scanner: BluetoothLeScanner? = null
    private var activeCallback: ScanCallback? = null

    @SuppressLint("MissingPermission")
    override fun startTelemetry(
        context: Context,
        deviceAddress: String,
        onBattery: (VendorBatteryState) -> Unit
    ) {
        stopTelemetry()
        if (!hasScanPermission(context)) {
            onBattery(VendorBatteryState(source = "NEED BT_SCAN PERM"))
            return
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        val adapter = btManager.adapter ?: return
        if (!adapter.isEnabled) return

        val leScanner = adapter.bluetoothLeScanner ?: return
        scanner = leScanner

        val filter = ScanFilter.Builder()
            .setManufacturerData(APPLE_COMPANY_ID, byteArrayOf(0x07, 0x19), byteArrayOf(0xFF.toByte(), 0xFF.toByte()))
            .build()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                // Never attribute another nearby person's AirPods battery to this device.
                val matches = runCatching { result.device.address.equals(deviceAddress, ignoreCase = true) }.getOrDefault(false)
                if (!matches) return
                val data = result.scanRecord?.getManufacturerSpecificData(APPLE_COMPANY_ID) ?: return
                parseContinuityPacket(data)?.let(onBattery)
            }
        }
        activeCallback = cb
        runCatching { leScanner.startScan(listOf(filter), settings, cb) }
            .onFailure { onBattery(VendorBatteryState(source = "SCAN_UNAVAILABLE")) }
        timeoutHandler.postDelayed(stopScan, 12_000)
    }

    @SuppressLint("MissingPermission")
    override fun stopTelemetry() {
        timeoutHandler.removeCallbacks(stopScan)
        val cb = activeCallback
        val sc = scanner
        if (cb != null && sc != null) {
            runCatching { sc.stopScan(cb) }
        }
        activeCallback = null
        scanner = null
    }

    internal fun parseContinuityPacket(data: ByteArray): VendorBatteryState? {
        if (data.size < 16 || data[0].toInt() != 0x07 || data[1].toInt() != 0x19) return null

        val status = data[5].toInt() and 0xFF
        val flipped = (status and 0x20) == 0 // Bit indicates primary pod side swap
        val battByteLR = data[6].toInt() and 0xFF
        val battByteCaseFlags = data[7].toInt() and 0xFF

        val rawA = (battByteLR shr 4) and 0x0F
        val rawB = battByteLR and 0x0F
        val rawCase = battByteCaseFlags and 0x0F
        val chargeFlags = (battByteCaseFlags shr 4) and 0x0F

        fun decodeNibble(n: Int): Int? = if (n in 0..10) n * 10 else null

        val leftRaw = if (flipped) rawB else rawA
        val rightRaw = if (flipped) rawA else rawB

        val leftCharging = (chargeFlags and (if (flipped) 0x02 else 0x01)) != 0
        val rightCharging = (chargeFlags and (if (flipped) 0x01 else 0x02)) != 0
        val caseCharging = (chargeFlags and 0x04) != 0

        return VendorBatteryState(
            left = decodeNibble(leftRaw),
            right = decodeNibble(rightRaw),
            casePercent = decodeNibble(rawCase),
            leftCharging = leftCharging,
            rightCharging = rightCharging,
            caseCharging = caseCharging,
            source = "BLE 0x004C LIVE"
        )
    }

    private fun hasScanPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    companion object {
        const val APPLE_COMPANY_ID = 0x004C
    }
}
