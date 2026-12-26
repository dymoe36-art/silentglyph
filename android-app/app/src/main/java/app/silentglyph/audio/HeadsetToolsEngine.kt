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
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.MaskSound
import app.silentglyph.model.ShieldMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlin.math.PI
import kotlin.math.sin

data class SavedDeviceProfile(
    val shieldMode: ShieldMode,
    val eqPreset: EqPreset,
    val volumeCeilingDb: Float,
    val maskSound: MaskSound,
    val eqGainsDb: List<Float> = eqPreset.gainsDb,
    val customEq: Boolean = false,
    val vendor: HeadsetVendor? = null
)

class HeadsetToolsEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onError: (String) -> Unit = {},
    private val acquireFocus: () -> Boolean = { true },
    private val releaseFocus: () -> Unit = {},
    private val onStatus: (String?) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val prefs = context.getSharedPreferences("silentglyph_profiles", Context.MODE_PRIVATE)
    private var toolJob: Job? = null
    @Volatile private var activeTrack: AudioTrack? = null

    fun inspectActiveHeadset(): HeadsetInfo {
        val headset = HeadsetRoutes.find(context)

        if (headset == null) return HeadsetInfo()

        val typeLabel = when (headset.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT A2DP"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "LE AUDIO"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED 3.5"
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB DAC"
            else -> "SPEAKER"
        }
        val connected = true
        val rate = headset.sampleRates?.maxOrNull() ?: 48000
        val name = headset.productName?.toString()?.takeIf { it.isNotBlank() } ?: "SYSTEM AUDIO"
        val address = if (headset.address.isNotBlank()) {
            headset.address
        } else {
            name.lowercase().replace(" ", "_")
        }

        return HeadsetInfo(
            name = name.uppercase(),
            address = address,
            typeLabel = typeLabel,
            isHeadsetConnected = connected,
            sampleRateHz = rate
        )
    }

    fun saveDeviceProfile(address: String, profile: SavedDeviceProfile) {
        prefs.edit()
            .putString("${address}_shield", profile.shieldMode.name)
            .putString("${address}_eq", profile.eqPreset.name)
            .putFloat("${address}_ceil", profile.volumeCeilingDb)
            .putString("${address}_mask", MaskSound.OFF.name)
            .putString("${address}_gains", profile.eqGainsDb.joinToString(","))
            .putBoolean("${address}_custom", profile.customEq)
            .putString("${address}_vendor", profile.vendor?.name)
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
                maskSound = MaskSound.OFF,
                eqGainsDb = prefs.getString("${address}_gains", null)?.split(",")
                    ?.map { it.toFloat().also { gain -> require(gain.isFinite() && gain in -12f..12f) } }
                    ?.takeIf { it.size == 10 } ?: EqPreset.valueOf(eq).gainsDb,
                customEq = prefs.getBoolean("${address}_custom", false),
                vendor = prefs.getString("${address}_vendor", null)?.let { HeadsetVendor.valueOf(it) }
            )
        }.getOrNull()
    }

    private fun startTool(action: suspend () -> Unit) {
        val previous = toolJob
        previous?.cancel()
        activeTrack?.let { runCatching { it.pause(); it.flush() } }
        toolJob = scope.launch(Dispatchers.IO) {
            previous?.join()
            try {
                check(acquireFocus()) { "Аудиовыход занят" }
                action()
            } catch (e: Exception) {
                if (isActive) onError("Тест недоступен: ${e.javaClass.simpleName}")
            } finally {
                releaseFocus()
                onStatus(null)
            }
        }
    }

    fun runChannelCheck() {
        startTool {
            onStatus("TESTING LEFT CHANNEL")
            playTone(freqHz = 440.0, durationMs = 650, leftGain = 0.12f, rightGain = 0.0f)
            onStatus("TESTING RIGHT CHANNEL")
            playTone(freqHz = 523.25, durationMs = 650, leftGain = 0.0f, rightGain = 0.12f)
            onStatus("TESTING CENTER STEREO")
            playTone(freqHz = 659.25, durationMs = 650, leftGain = 0.1f, rightGain = 0.1f)
            onStatus(null)
        }
    }

    fun runFindMyBuds() {
        startTool {
            onStatus("LOCATE CHIRP (REMOVE BUDS)")
            for (step in 1..4) {
                val amp = 0.025f * step
                playTone(freqHz = 2850.0, durationMs = 320, leftGain = amp, rightGain = amp)
                delay(160)
            }
            onStatus(null)
        }
    }

    private suspend fun playTone(freqHz: Double, durationMs: Int, leftGain: Float, rightGain: Float) {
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

    private suspend fun writeStaticPcm(sampleRate: Int, stereoPcm: ShortArray) {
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
        activeTrack = track
        try {
            HeadsetRoutes.protect(track, context) { cancelTool() }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            check(track.write(stereoPcm, 0, stereoPcm.size) == stereoPcm.size) { "AudioTrack write incomplete" }
            track.play()
            val sleepMs = (stereoPcm.size / 2L * 1000L) / sampleRate + 60L
            delay(sleepMs)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            if (activeTrack === track) activeTrack = null
        }
    }

    fun cancelTool() {
        toolJob?.cancel()
        activeTrack?.let { runCatching { it.pause(); it.flush() } }
        toolJob = null
        onStatus(null)
    }
}
