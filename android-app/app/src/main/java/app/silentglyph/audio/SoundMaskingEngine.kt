package app.silentglyph.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.silentglyph.model.MaskSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural stereo noise masking generator (zero external audio files needed).
 * Helps passively mask external conversations / transit rumble when earbuds lack hardware ANC.
 */
class SoundMaskingEngine(private val context: Context, private val scope: CoroutineScope, private val onError: (String) -> Unit) {

    private val sampleRate = 44100
    private var job: Job? = null
    @Volatile private var audioTrack: AudioTrack? = null

    @Volatile
    private var currentSound: MaskSound = MaskSound.OFF

    @Volatile
    private var targetGain: Float = 0.28f

    fun update(sound: MaskSound, volume: Float) {
        targetGain = volume.coerceIn(0f, 1f)
        if (sound == currentSound && (sound == MaskSound.OFF || job?.isActive == true)) {
            return
        }
        currentSound = sound
        if (sound == MaskSound.OFF) {
            stop()
        } else if (job?.isActive != true) {
            startLoop()
        }
    }

    private fun startLoop() {
        val previous = job
        previous?.cancel()
        job = scope.launch(Dispatchers.IO) {
            previous?.join()
            if (currentSound == MaskSound.OFF) return@launch
            var ownedTrack: AudioTrack? = null
            try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            check(minBuf > 0) { "AudioTrack buffer unavailable" }
            val bufferSamples = maxOf(minBuf / 4, 2048) * 2
            val pcm = ShortArray(bufferSamples)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSamples * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            ownedTrack = track
            audioTrack = track
            check(track.state == AudioTrack.STATE_INITIALIZED)
            HeadsetRoutes.protect(track, context) { onError("Аудиовыход изменился. Звук остановлен.") }
            track.play()

            // Filter states per channel
            var brownL = 0.0
            var brownR = 0.0
            val pinkL = DoubleArray(7)
            val pinkR = DoubleArray(7)
            var cabinPhase = 0.0
            var smoothGain = 0.0
            var rainLpL = 0.0
            var rainLpR = 0.0

            try {
                while (isActive && currentSound != MaskSound.OFF) {
                    val mode = currentSound
                    val target = targetGain.toDouble()
                    var i = 0
                    while (i < pcm.size) {
                        smoothGain += (target - smoothGain) * 0.0015
                        val wL = Random.nextDouble(-1.0, 1.0)
                        val wR = Random.nextDouble(-1.0, 1.0)

                        val sL: Double
                        val sR: Double
                        when (mode) {
                            MaskSound.BROWN -> {
                                brownL = (brownL + 0.02 * wL) / 1.02
                                brownR = (brownR + 0.02 * wR) / 1.02
                                sL = brownL * 3.4
                                sR = brownR * 3.4
                            }
                            MaskSound.PINK -> {
                                sL = nextPink(pinkL, wL) * 0.14
                                sR = nextPink(pinkR, wR) * 0.14
                            }
                            MaskSound.CABIN -> {
                                brownL = (brownL + 0.015 * wL) / 1.015
                                brownR = (brownR + 0.015 * wR) / 1.015
                                cabinPhase += (2.0 * PI * 92.0) / sampleRate
                                val hum = sin(cabinPhase) * 0.09 + sin(cabinPhase * 1.5) * 0.04
                                sL = brownL * 3.0 + hum
                                sR = brownR * 3.0 + hum
                            }
                            MaskSound.RAIN -> {
                                rainLpL = rainLpL * 0.86 + wL * 0.14
                                rainLpR = rainLpR * 0.86 + wR * 0.14
                                val sparkle = if (Random.nextDouble() > 0.9965) wL * 0.35 else 0.0
                                sL = (rainLpL * 0.72 + sparkle) * 0.65
                                sR = (rainLpR * 0.72 + sparkle * 0.6) * 0.65
                            }
                            MaskSound.OFF -> {
                                sL = 0.0
                                sR = 0.0
                            }
                        }

                        val outL = (sL * smoothGain * 24000.0).coerceIn(-32767.0, 32767.0)
                        val outR = (sR * smoothGain * 24000.0).coerceIn(-32767.0, 32767.0)
                        pcm[i] = outL.toInt().toShort()
                        pcm[i + 1] = outR.toInt().toShort()
                        i += 2
                    }
                    var offset = 0
                    while (isActive && offset < pcm.size) {
                        val written = track.write(pcm, offset, pcm.size - offset)
                        check(written > 0) { "AudioTrack write failed: $written" }
                        offset += written
                    }
                }
            } finally {
                runCatching { track.stop() }
            }
            } catch (e: Exception) {
                if (isActive) onError("Маскировка недоступна: ${e.javaClass.simpleName}")
            } finally {
                runCatching { ownedTrack?.release() }
                if (audioTrack === ownedTrack) audioTrack = null
            }
        }
    }

    private fun nextPink(state: DoubleArray, white: Double): Double {
        state[0] = 0.99886 * state[0] + white * 0.0555179
        state[1] = 0.99332 * state[1] + white * 0.0750759
        state[2] = 0.96900 * state[2] + white * 0.1538520
        state[3] = 0.86650 * state[3] + white * 0.3104856
        state[4] = 0.55000 * state[4] + white * 0.5329522
        state[5] = -0.7616 * state[5] - white * 0.0168980
        val out = state[0] + state[1] + state[2] + state[3] + state[4] + state[5] + state[6] + white * 0.5362
        state[6] = white * 0.115926
        return out
    }

    fun stop() {
        currentSound = MaskSound.OFF
        job?.cancel()
        // The worker exclusively owns release; pause unblocks a pending write.
        audioTrack?.let { runCatching { it.pause(); it.flush() } }
    }
}
