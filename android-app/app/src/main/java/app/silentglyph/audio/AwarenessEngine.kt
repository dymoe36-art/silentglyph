package app.silentglyph.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Handles stock-Android microphone features:
 * - Attaches hardware NoiseSuppressor / EchoCanceler / AGC to clean up voice input.
 * - Ambient Duck: lowers media stream volume temporarily when nearby speech/sound spikes.
 * - Hear-Through: low-latency pass-through with voice bandpass & noise gate.
 */
class AwarenessEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTelemetry: (level: Float, triggered: Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var job: Job? = null
    @Volatile private var activeRecorder: AudioRecord? = null
    @Volatile private var activeTrack: AudioTrack? = null

    @Volatile private var hearThrough: Boolean = false
    @Volatile private var hearThroughGain: Float = 0.55f
    @Volatile private var ambientDuck: Boolean = false
    @Volatile private var duckThreshold: Float = 0.35f

    private var savedMediaVolume: Int? = null
    private var lastTriggerMs: Long = 0L
    private var duckedMediaVolume: Int? = null

    fun update(
        hearThroughEnabled: Boolean,
        hearGain: Float,
        duckEnabled: Boolean,
        threshold: Float
    ) {
        hearThrough = hearThroughEnabled
        hearThroughGain = hearGain.coerceIn(0f, 1.5f)
        ambientDuck = duckEnabled
        duckThreshold = threshold.coerceIn(0.1f, 0.9f)

        val needed = hearThroughEnabled || duckEnabled
        if (needed && job?.isActive != true) {
            start()
        } else if (!needed) {
            stop()
        }
    }

    @SuppressLint("MissingPermission")
    private fun start() {
        val previous = job
        previous?.cancel()
        job = scope.launch(Dispatchers.IO) {
            previous?.join()
            if (!hearThrough && !ambientDuck) return@launch
            val sampleRate = 16000
            val minRecBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minRecBuf <= 0) {
                onError("Микрофон не поддерживает выбранный формат")
                return@launch
            }

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minRecBuf, 1024)
                )
            }.getOrNull() ?: run {
                onError("Не удалось открыть микрофон")
                return@launch
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                onError("Микрофон занят или недоступен")
                return@launch
            }

            activeRecorder = recorder
            val ns = if (NoiseSuppressor.isAvailable()) {
                runCatching { NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
            } else null
            val aec = if (AcousticEchoCanceler.isAvailable()) {
                runCatching { AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
            } else null
            val agc = if (AutomaticGainControl.isAvailable()) {
                runCatching { AutomaticGainControl.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
            } else null

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minRecBuf, 1024))
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            activeTrack = track
            val inBuf = ShortArray(320) // ~20 ms frames
            val outBuf = ShortArray(320)
            val voiceFilter = VoiceBandFilter(sampleRate)
            var envelope = 0f
            var gateGain = 0f
            var smoothRms = 0f
            var lastTelemetry = 0L

            try {
                if (hearThrough) checkNotNull(track) { "AudioTrack unavailable" }
                if (track != null) HeadsetRoutes.protect(track, context) {
                    onError("Аудиовыход изменился. Микрофон остановлен.")
                }
                recorder.startRecording()
                track?.play()
                while (isActive && (hearThrough || ambientDuck)) {
                    val read = recorder.read(inBuf, 0, inBuf.size)
                    check(read > 0) { "AudioRecord read failed: $read" }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val x = inBuf[i] / 32768f
                        sumSq += (x * x).toDouble()

                        val filtered = voiceFilter.process(x)
                        // Smooth the gate rather than chopping individual waveform crossings.
                        envelope += 0.005f * (abs(filtered) - envelope)
                        val gateTarget = if (envelope > 0.004f) 1f else 0f
                        gateGain += 0.005f * (gateTarget - gateGain)
                        val gated = filtered * gateGain
                        outBuf[i] = (gated * hearThroughGain * 26000f)
                            .coerceIn(-32767f, 32767f)
                            .toInt()
                            .toShort()
                    }

                    val rms = sqrt(sumSq / read).toFloat()
                    smoothRms = smoothRms * 0.72f + rms * 0.28f
                    val normalized = (smoothRms * 3.8f).coerceIn(0f, 1f)

                    if (hearThrough) {
                        checkNotNull(track) { "AudioTrack unavailable" }
                        check(track.write(outBuf, 0, read) > 0) { "AudioTrack write failed" }
                    }

                    val now = android.os.SystemClock.elapsedRealtime()
                    var triggered = false
                    if (ambientDuck) {
                        if (normalized >= duckThreshold) {
                            if (savedMediaVolume == null) {
                                val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                savedMediaVolume = current
                                val ducked = (current * 0.3f).toInt().coerceAtLeast(0)
                                duckedMediaVolume = ducked
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, ducked, 0)
                            }
                            lastTriggerMs = now
                            triggered = true
                        } else if (savedMediaVolume != null && now - lastTriggerMs > 1800L) {
                            restoreVolume()
                        } else if (savedMediaVolume != null) {
                            triggered = true
                        }
                    } else if (savedMediaVolume != null) {
                        restoreVolume()
                    }

                    if (now - lastTelemetry >= 100) {
                        onTelemetry(normalized, triggered)
                        lastTelemetry = now
                    }
                }
            } catch (e: Exception) {
                if (isActive) onError("Микрофон остановлен: ${e.javaClass.simpleName}")
            } finally {
                restoreVolume()
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { track?.stop() }
                runCatching { track?.release() }
                runCatching { ns?.release() }
                runCatching { aec?.release() }
                runCatching { agc?.release() }
                if (activeRecorder === recorder) activeRecorder = null
                if (activeTrack === track) activeTrack = null
                onTelemetry(0f, false)
            }
        }
    }

    private fun restoreVolume() {
        savedMediaVolume?.let { prev ->
            runCatching {
                if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == duckedMediaVolume) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0)
                }
            }
        }
        savedMediaVolume = null
        duckedMediaVolume = null
    }

    fun stop() {
        hearThrough = false
        ambientDuck = false
        job?.cancel()
        runCatching { activeRecorder?.stop() }
        runCatching { activeTrack?.pause(); activeTrack?.flush() }
        restoreVolume()
        onTelemetry(0f, false)
    }
}
