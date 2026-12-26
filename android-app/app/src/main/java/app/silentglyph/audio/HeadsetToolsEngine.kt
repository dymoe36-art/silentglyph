package app.silentglyph.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import app.silentglyph.model.EqPreset
import app.silentglyph.model.HeadsetInfo
import app.silentglyph.model.MaskSound
import app.silentglyph.model.ShieldMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class SavedDeviceProfile(
    val shieldMode: ShieldMode,
    val eqPreset: EqPreset,
    val volumeCeilingDb: Float,
    val maskSound: MaskSound
)

class HeadsetToolsEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onStatus: (String?) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val prefs = context.getSharedPreferences("silentglyph_profiles", Context.MODE_PRIVATE)
    private var toolJob: Job? = null

    fun inspectActiveHeadset(): HeadsetInfo {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val headset = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        } ?: devices.firstOrNull()

        if (headset == null) return HeadsetInfo()

        val typeLabel = when (headset.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT A2DP"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "LE AUDIO"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED 3.5"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC"
            else -> "SPEAKER"
        }
        val connected = headset.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        val rate = headset.sampleRates.maxOrNull() ?: 48000
        val name = headset.productName?.toString()?.takeIf { it.isNotBlank() } ?: "SYSTEM AUDIO"
        val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && headset.address.isNotBlank()) {
            headset.address
        } else {
            name.lowercase().replace(" ", "_")
        }

        return HeadsetInfo(
            name = name.uppercase(),
            address = address,
            typeLabel = typeLabel,
            isHeadsetConnected = connected,
            sampleRateHz = rate,
            supportsDynamics = true
        )
    }

    fun saveDeviceProfile(address: String, profile: SavedDeviceProfile) {
        prefs.edit()
            .putString("${address}_shield", profile.shieldMode.name)
            .putString("${address}_eq", profile.eqPreset.name)
            .putFloat("${address}_ceil", profile.volumeCeilingDb)
            .putString("${address}_mask", profile.maskSound.name)
            .apply()
    }

    fun loadDeviceProfile(address: String): SavedDeviceProfile? {
        val shield = prefs.getString("${address}_shield", null) ?: return null
        val eq = prefs.getString("${address}_eq", null) ?: return null
        val ceil = prefs.getFloat("${address}_ceil", -3f)
        val mask = prefs.getString("${address}_mask", null) ?: MaskSound.OFF.name
        return runCatching {
            SavedDeviceProfile(
                shieldMode = ShieldMode.valueOf(shield),
                eqPreset = EqPreset.valueOf(eq),
                volumeCeilingDb = ceil,
                maskSound = MaskSound.valueOf(mask)
            )
        }.getOrNull()
    }

    fun runChannelCheck() {
        cancelTool()
        toolJob = scope.launch(Dispatchers.Default) {
            onStatus("TESTING LEFT CHANNEL")
            playTone(freqHz = 440.0, durationMs = 650, leftGain = 0.7f, rightGain = 0.0f)
            onStatus("TESTING RIGHT CHANNEL")
            playTone(freqHz = 523.25, durationMs = 650, leftGain = 0.0f, rightGain = 0.7f)
            onStatus("TESTING CENTER STEREO")
            playTone(freqHz = 659.25, durationMs = 650, leftGain = 0.5f, rightGain = 0.5f)
            onStatus(null)
        }
    }

    fun runWaterDustEject() {
        cancelTool()
        toolJob = scope.launch(Dispatchers.Default) {
            onStatus("EJECT SWEEP 165 HZ")
            val sr = 44100
            val totalSamples = sr * 4
            val pcm = ShortArray(totalSamples * 2)
            for (n in 0 until totalSamples) {
                val t = n.toDouble() / sr
                val pulse = if ((t * 4.0).toInt() % 2 == 0) 0.95 else 0.25
                val sample = (sin(2.0 * PI * 165.0 * t) * pulse * 27000.0).toInt().toShort()
                pcm[n * 2] = sample
                pcm[n * 2 + 1] = sample
            }
            writeStaticPcm(sr, pcm)
            onStatus(null)
        }
    }

    fun runFindMyBuds() {
        cancelTool()
        toolJob = scope.launch(Dispatchers.Default) {
            onStatus("LOCATE CHIRP (REMOVE BUDS)")
            for (step in 1..4) {
                val amp = 0.2f * step
                playTone(freqHz = 2850.0, durationMs = 320, leftGain = amp, rightGain = amp)
                Thread.sleep(160)
            }
            onStatus(null)
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, leftGain: Float, rightGain: Float) {
        val sr = 44100
        val frames = (sr * durationMs) / 1000
        val pcm = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val env = when {
                i < 800 -> i / 800.0
                i > frames - 800 -> (frames - i) / 800.0
                else -> 1.0
            }
            val raw = sin(2.0 * PI * freqHz * i / sr) * env * 26000.0
            pcm[i * 2] = (raw * leftGain).toInt().toShort()
            pcm[i * 2 + 1] = (raw * rightGain).toInt().toShort()
        }
        writeStaticPcm(sr, pcm)
    }

    private fun writeStaticPcm(sampleRate: Int, stereoPcm: ShortArray) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(stereoPcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(stereoPcm, 0, stereoPcm.size)
            track.play()
            val sleepMs = (stereoPcm.size / 2L * 1000L) / sampleRate + 60L
            Thread.sleep(sleepMs)
        } catch (_: InterruptedException) {
            // Cancelled intentionally
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun cancelTool() {
        toolJob?.cancel()
        toolJob = null
        onStatus(null)
    }
}
