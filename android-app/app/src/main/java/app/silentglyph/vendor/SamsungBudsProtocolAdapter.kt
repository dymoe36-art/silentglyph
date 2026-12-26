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
 * Samsung Galaxy Buds (Buds2 / Buds2 Pro / Buds FE / Buds3 / Buds3 Pro) RFCOMM adapter.
 *
 * Uses Galaxy Buds Manager RFCOMM UUID with SOM (0xFD) / EOM (0xDD) framing and CRC-16.
 */
class SamsungBudsProtocolAdapter : VendorProtocolAdapter {
    override val vendor: HeadsetVendor = HeadsetVendor.SAMSUNG_BUDS

    private val budsUuid: UUID = UUID.fromString("2e73a4ad-332d-41fc-90e2-16bef06523f2")

    override fun setAncMode(
        context: Context,
        deviceAddress: String,
        mode: HardwareAncMode
    ): VendorCommandResult {
        // Samsung MsgID.NOISE_CONTROLS = 0x78 (0=OFF, 1=ANC, 2=AMBIENT, 3=ADAPTIVE)
        val controlByte: Byte = when (mode) {
            HardwareAncMode.ANC_HIGH, HardwareAncMode.ANC_MID, HardwareAncMode.ANC_LOW -> 0x01
            HardwareAncMode.TRANSPARENCY -> 0x02
            HardwareAncMode.ADAPTIVE -> 0x03
            HardwareAncMode.OFF -> 0x00
        }
        val frame = buildBudsFrame(msgId = 0x78, payload = byteArrayOf(controlByte))
        return sendBudsFrame(context, deviceAddress, frame, "Buds Noise Control → ${mode.label}")
    }

    override fun setSpecialFeature(
        context: Context,
        deviceAddress: String,
        featureId: String,
        enabled: Boolean
    ): VendorCommandResult {
        return when (featureId) {
            "sam_touch_lock" -> {
                val frame = buildBudsFrame(msgId = 0x90, payload = byteArrayOf(if (enabled) 0x01 else 0x00))
                sendBudsFrame(context, deviceAddress, frame, "Buds Touch Lock → ${if (enabled) "ON" else "OFF"}")
            }
            else -> VendorCommandResult(false, "Handled in Acoustic DSP / Mic Engine")
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendBudsFrame(
        context: Context,
        deviceAddress: String,
        frame: ByteArray,
        okLabel: String
    ): VendorCommandResult {
        if (!hasConnectPermission(context)) {
            return VendorCommandResult(false, "Grant BLUETOOTH_CONNECT for Galaxy Buds SPP")
        }
        if (deviceAddress.isBlank() || deviceAddress == "default" || !deviceAddress.contains(":")) {
            return VendorCommandResult(false, "No paired MAC · Galaxy Buds DSP profile active")
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return VendorCommandResult(false, "Bluetooth unavailable")
        val adapter = btManager.adapter ?: return VendorCommandResult(false, "Bluetooth unavailable")
        var socket: BluetoothSocket? = null
        return try {
            socket = adapter.getRemoteDevice(deviceAddress).createRfcommSocketToServiceRecord(budsUuid)
            socket.connect()
            socket.outputStream.write(frame)
            socket.outputStream.flush()
            VendorCommandResult(true, "SPP OK · $okLabel")
        } catch (_: Throwable) {
            VendorCommandResult(false, "Galaxy Wearable holds socket · DSP fallback active")
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun buildBudsFrame(msgId: Int, payload: ByteArray): ByteArray {
        val len = 1 + payload.size + 2 // msgId + payload + crc
        val header = byteArrayOf((len and 0xFF).toByte(), ((len shr 8) and 0xFF).toByte(), msgId.toByte())
        val body = header + payload
        val crc = crc16Ccitt(msgId.toByte(), payload)
        return byteArrayOf(0xFD.toByte()) + body +
            byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte(), 0xDD.toByte())
    }

    private fun crc16Ccitt(msgId: Byte, payload: ByteArray): Int {
        var crc = 0
        for (b in byteArrayOf(msgId) + payload) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x1021) and 0xFFFF else (crc shl 1) and 0xFFFF
            }
        }
        return crc
    }

    private fun hasConnectPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
}
