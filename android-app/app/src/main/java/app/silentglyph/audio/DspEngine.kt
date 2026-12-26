package app.silentglyph.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.EQ_FREQUENCIES_HZ
import app.silentglyph.model.ShieldMode
import kotlin.math.abs

/** Session-bound effects. Never attaches to deprecated global output session 0. */
class DspEngine {
    private var currentSessionId = -1
    private var dynamics: DynamicsProcessing? = null
    private var fallbackEq: Equalizer? = null
    var backendName: String = "OFF"
        private set

    fun attachToSession(sessionId: Int, state: AudioUiState): String {
        if (!state.engineEnabled || !state.headset.isHeadsetConnected || sessionId <= 0) {
            release()
            backendName = when {
                !state.engineEnabled -> "OFF"
                !state.headset.isHeadsetConnected -> "NO_HEADSET"
                else -> "WAITING_SESSION"
            }
            return backendName
        }
        if (sessionId != currentSessionId) {
            release()
            currentSessionId = sessionId
        }
        ensureInitialized()
        runCatching { applyState(state) }.onFailure {
            release()
            backendName = "UNAVAILABLE"
        }
        return backendName
    }

    private fun ensureInitialized() {
        if (dynamics != null || fallbackEq != null) return
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                true, EQ_FREQUENCIES_HZ.size, true, 3, false, 0, true
            ).build()
            val dp = DynamicsProcessing(0, currentSessionId, config)
            dynamics = dp // Own the effect before configuration, so failure also releases it.
            check(dp.hasControl())
            val cutoffs = floatArrayOf(45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f)
            cutoffs.forEachIndexed { index, cutoff ->
                val band = dp.getPreEqBandByChannelIndex(0, index)
                band.cutoffFrequency = cutoff
                band.isEnabled = true
                dp.setPreEqBandAllChannelsTo(index, band)
            }
            val mbcCutoffs = floatArrayOf(220f, 2200f, 20000f)
            mbcCutoffs.forEachIndexed { index, cutoff ->
                val band = dp.getMbcBandByChannelIndex(0, index)
                band.cutoffFrequency = cutoff
                band.attackTime = if (index == 2) 3f else 12f
                band.releaseTime = if (index == 2) 60f else 160f
                band.noiseGateThreshold = -90f
                band.expanderRatio = 1f
                dp.setMbcBandAllChannelsTo(index, band)
            }
            dp.enabled = true
            check(dp.enabled)
            backendName = "DYNAMICS_PROC"
        } catch (_: RuntimeException) {
            runCatching { dynamics?.release() }
            dynamics = null
            try {
                val eq = Equalizer(0, currentSessionId)
                fallbackEq = eq
                check(eq.hasControl())
                eq.enabled = true
                check(eq.enabled)
                backendName = "EQ_ONLY"
            } catch (_: RuntimeException) {
                runCatching { fallbackEq?.release() }
                fallbackEq = null
                backendName = "UNAVAILABLE"
            }
        }
    }

    private fun applyState(state: AudioUiState) {
        val gains = state.effectiveGainsDb
        dynamics?.let { dp ->
            check(dp.hasControl() && dp.enabled)
            gains.forEachIndexed { index, gain ->
                val band = dp.getPreEqBandByChannelIndex(0, index)
                band.gain = gain
                dp.setPreEqBandAllChannelsTo(index, band)
            }
            val ratios = when (state.shieldMode) {
                ShieldMode.LIBRARY -> 4.5f
                ShieldMode.STRICT -> 3f
                ShieldMode.LOW -> 1.8f
                ShieldMode.OFF -> 1f
            }
            val thresholds = when (state.shieldMode) {
                ShieldMode.LIBRARY -> -24f
                ShieldMode.STRICT -> -18f
                ShieldMode.LOW -> -12f
                ShieldMode.OFF -> 0f
            }
            for (index in 0..2) {
                val band = dp.getMbcBandByChannelIndex(0, index)
                band.isEnabled = state.shieldMode != ShieldMode.OFF
                band.threshold = if (index == 2) thresholds else -18f
                band.ratio = if (index == 2) ratios else 1.6f
                band.preGain = 0f
                band.postGain = 0f
                dp.setMbcBandAllChannelsTo(index, band)
            }
            val limiter = dp.getLimiterByChannelIndex(0)
            limiter.isEnabled = true
            limiter.attackTime = 1.5f
            limiter.releaseTime = 45f
            limiter.ratio = 10f
            limiter.threshold = minOf(state.volumeCeilingDb, state.shieldMode.ceilingDb)
            limiter.postGain = 0f
            dp.setLimiterAllChannelsTo(limiter)
        }
        fallbackEq?.let { eq ->
            check(eq.hasControl() && eq.enabled)
            val range = eq.bandLevelRange
            // Legacy EQ offers no limiter. Reserve headroom rather than adding loudness gain.
            val headroom = (gains.maxOrNull() ?: 0f).coerceAtLeast(0f)
            for (band in 0 until eq.numberOfBands.toInt()) {
                val hz = eq.getCenterFreq(band.toShort()) / 1000f
                val nearest = EQ_FREQUENCIES_HZ.indices.minByOrNull { abs(EQ_FREQUENCIES_HZ[it] - hz) } ?: 0
                val millibels = ((gains[nearest] - headroom) * 100).toInt()
                    .coerceIn(range[0].toInt(), range[1].toInt())
                eq.setBandLevel(band.toShort(), millibels.toShort())
            }
        }
    }

    fun release() {
        runCatching { dynamics?.release() }
        runCatching { fallbackEq?.release() }
        dynamics = null
        fallbackEq = null
        currentSessionId = -1
        backendName = "OFF"
    }
}
