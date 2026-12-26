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
 * Nothing Ear / Ear (a) / Ear (2) / CMF Buds RFCOMM SPP adapter.
 *
 * Uses standard SPP UUID to send framed packets when Bluetooth is connected and the
 * Nothing X app isn't exclusively holding the RFCOMM socket. Packet header follows the
 * 0x55 0x60 0x01 envelope family with CRC-16/Modbus trailer.
 */
class NothingProtocolAdapter : VendorProtocolAdapter {
    override val vendor: HeadsetVendor = HeadsetVendor.NOTHING

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    override fun setAncMode(
        context: Context,
        deviceAddress: String,
        mode: HardwareAncMode
    ): VendorCommandResult {
        if (!hasConnectPermission(context)) {
            return VendorCommandResult(false, "Grant BLUETOOTH_CONNECT for Nothing SPP")
        }
        val modeByte: Byte = when (mode) {
            HardwareAncMode.ANC_HIGH -> 0x01
            HardwareAncMode.ANC_MID -> 0x02
            HardwareAncMode.ANC_LOW -> 0x03
            HardwareAncMode.ADAPTIVE -> 0x04
            HardwareAncMode.TRANSPARENCY -> 0x07
            HardwareAncMode.OFF -> 0x05
        }
        val frame = buildPacket(commandId = 0xF00F, payload = byteArrayOf(0x01, modeByte, 0x00))
        return sendRawFrame(context, deviceAddress, frame, "Nothing ANC → ${mode.label}")
    }

    override fun setSpecialFeature(
        context: Context,
        deviceAddress: String,
        featureId: String,
        enabled: Boolean
    ): VendorCommandResult {
        return when (featureId) {
            "nth_low_lag" -> {
                val frame = buildPacket(0xF040, byteArrayOf(if (enabled) 0x01 else 0x02))
                sendRawFrame(context, deviceAddress, frame, "Nothing Low Lag → ${if (enabled) "ON" else "OFF"}")
            }
            "nth_in_ear" -> {
                val frame = buildPacket(0xF004, byteArrayOf(0x01, 0x01, if (enabled) 0x01 else 0x00))
                sendRawFrame(context, deviceAddress, frame, "In-Ear Pause → ${if (enabled) "ON" else "OFF"}")
            }
            else -> VendorCommandResult(false, "Applied via Acoustic DSP")
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendRawFrame(
        context: Context,
        deviceAddress: String,
        frame: ByteArray,
        okLabel: String
    ): VendorCommandResult {
        if (deviceAddress.isBlank() || deviceAddress == "default" || !deviceAddress.contains(":")) {
            return VendorCommandResult(false, "No paired MAC · DSP fallback active ($okLabel)")
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return VendorCommandResult(false, "Bluetooth unavailable")
        val adapter = btManager.adapter ?: return VendorCommandResult(false, "Bluetooth unavailable")
        var socket: BluetoothSocket? = null
        return try {
            val device = adapter.getRemoteDevice(deviceAddress)
            socket = device.createRfcommSocketToServiceRecord(sppUuid)
            socket.connect()
            socket.outputStream.write(frame)
            socket.outputStream.flush()
            VendorCommandResult(true, "SPP OK · $okLabel")
        } catch (t: Throwable) {
            VendorCommandResult(false, "Nothing X busy or firmware mismatch · DSP fallback")
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun buildPacket(commandId: Int, payload: ByteArray): ByteArray {
        val header = byteArrayOf(
            0x55, 0x60, 0x01,
            (commandId and 0xFF).toByte(),
            ((commandId shr 8) and 0xFF).toByte(),
            payload.size.toByte(),
            0x00, 0x01
        )
        val body = header + payload
        val crc = crc16Modbus(body)
        return body + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte())
    }

    private fun crc16Modbus(bytes: ByteArray): Int {
        var crc = 0xFFFF
        for (b in bytes) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1) != 0) (crc shr 1) xor 0xA001 else crc shr 1
            }
        }
        return crc and 0xFFFF
    }

    private fun hasConnectPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
}
