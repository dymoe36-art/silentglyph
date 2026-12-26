package app.silentglyph.vendor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.silentglyph.model.HardwareAncMode
import app.silentglyph.model.HeadsetVendor
import java.util.UUID

/**
 * Sony WF/WH (1000XM3–XM5, LinkBuds, ULT) RFCOMM protocol adapter.
 *
 * Maps Sony Headphones Connect / Sound Connect v1 & v2 SPP UUIDs for ANC / Ambient
 * mode and Ambient Sound Level (0–20). Note: close Sony Sound Connect first if it holds
 * the single RFCOMM slot.
 */
class SonyProtocolAdapter : VendorProtocolAdapter {
    override val vendor: HeadsetVendor = HeadsetVendor.SONY

    private val uuidV2: UUID = UUID.fromString("956c7b26-d49a-4ba8-b03f-b17d393cb6e2")
    private val uuidV1: UUID = UUID.fromString("96cc203e-5068-46ad-b32d-e316f5e069ba")

    override fun setAncMode(
        context: Context,
        deviceAddress: String,
        mode: HardwareAncMode
    ): VendorCommandResult {
        val (ncAsm, level) = when (mode) {
            HardwareAncMode.ANC_HIGH -> 0x02 to 0x00
            HardwareAncMode.TRANSPARENCY -> 0x01 to 0x14
            else -> 0x00 to 0x00
        }
        val payload = byteArrayOf(0x68, 0x01, ncAsm.toByte(), 0x00, level.toByte())
        return sendSonyFrame(context, deviceAddress, payload, "Sony → ${mode.label}")
    }

    override fun setAmbientLevel(
        context: Context,
        deviceAddress: String,
        level: Int
    ): VendorCommandResult {
        val clamped = level.coerceIn(0, 20)
        val payload = byteArrayOf(0x68, 0x01, 0x01, 0x00, clamped.toByte())
        return sendSonyFrame(context, deviceAddress, payload, "Sony Ambient → $clamped/20")
    }

    @SuppressLint("MissingPermission")
    private fun sendSonyFrame(
        context: Context,
        deviceAddress: String,
        payload: ByteArray,
        okLabel: String
    ): VendorCommandResult {
        if (!hasConnectPermission(context)) {
            return VendorCommandResult(false, "Grant BLUETOOTH_CONNECT for Sony SPP")
        }
        if (deviceAddress.isBlank() || deviceAddress == "default" || !deviceAddress.contains(":")) {
            return VendorCommandResult(false, "No paired MAC · LDAC Anti-Leak DSP active")
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return VendorCommandResult(false, "Bluetooth unavailable")
        val adapter = btManager.adapter ?: return VendorCommandResult(false, "Bluetooth unavailable")
        val frame = buildEscapedFrame(payload)

        for (uuid in listOf(uuidV2, uuidV1)) {
            var socket: BluetoothSocket? = null
            try {
                socket = adapter.getRemoteDevice(deviceAddress).createRfcommSocketToServiceRecord(uuid)
                socket.connect()
                socket.outputStream.write(frame)
                socket.outputStream.flush()
                return VendorCommandResult(true, "SPP OK · $okLabel")
            } catch (_: Throwable) {
                runCatching { socket?.close() }
            } finally {
                runCatching { socket?.close() }
            }
        }
        return VendorCommandResult(false, "Close Sony Sound Connect or keep DSP fallback")
    }

    // Sony MDR framing: 0x3E header + payload + checksum + 0x3C trailer
    private fun buildEscapedFrame(payload: ByteArray): ByteArray {
        val core = byteArrayOf(0x0C, 0x00) +
            byteArrayOf(0x00, 0x00, 0x00, payload.size.toByte()) + payload
        val checksum = (core.sumOf { it.toInt() and 0xFF } and 0xFF).toByte()
        return byteArrayOf(0x3E) + core + checksum + 0x3C
    }

    private fun hasConnectPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
}
