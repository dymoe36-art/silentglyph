package app.silentglyph.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.EQ_FREQUENCIES_HZ
import kotlin.math.abs

/**
 * Stock-Android (no-root) DSP engine built around API 28+ DynamicsProcessing:
 * - Pre-EQ: 10-band user curve + Anti-Leakage high-mid notch (1.8–8 kHz)
 * - MBC: Gentle multi-band compression so quiet content stays audible without raising volume
 * - Limiter: Hard peak ceiling to protect hearing and prevent external sound bleed
 * Falls back cleanly to Equalizer + BassBoost + Virtualizer + LoudnessEnhancer if a vendor
 * ROM refuses global session 0 DynamicsProcessing.
 */
class DspEngine {

    private var currentSessionId: Int = 0
    private var dynamics: DynamicsProcessing? = null
    private var fallbackEq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    var backendName: String = "DYNAMICS_PROC"
        private set

    fun attachToSession(sessionId: Int, state: AudioUiState): String {
        if (sessionId != currentSessionId) {
            release()
            currentSessionId = sessionId
        }
        ensureInitialized()
        applyState(state)
        return backendName
    }

    private fun ensureInitialized() {
        if (dynamics != null || fallbackEq != null) return

        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                /* channelCount = */ 2,
                /* preEqInUse = */ true,
                /* preEqBandCount = */ EQ_FREQUENCIES_HZ.size,
                /* mbcInUse = */ true,
                /* mbcBandCount = */ 3,
                /* postEqInUse = */ false,
                /* postEqBandCount = */ 0,
                /* limiterInUse = */ true
            ).build()

            val dp = DynamicsProcessing(0, currentSessionId, config)
            setupCutoffFrequencies(dp)
            dp.enabled = true
            dynamics = dp
            backendName = "DYNAMICS_PROC"
        } catch (_: Throwable) {
            dynamics = null
            try {
                fallbackEq = Equalizer(0, currentSessionId).apply { enabled = true }
                loudnessEnhancer = runCatching {
                    LoudnessEnhancer(currentSessionId).apply { enabled = true }
                }.getOrNull()
                backendName = "LEGACY_EQ"
            } catch (_: Throwable) {
                backendName = "UNAVAILABLE"
            }
        }

        if (bassBoost == null) {
            bassBoost = runCatching {
                BassBoost(0, currentSessionId).apply { enabled = true }
            }.getOrNull()
        }
        if (virtualizer == null) {
            virtualizer = runCatching {
                Virtualizer(0, currentSessionId).apply { enabled = true }
            }.getOrNull()
        }
    }

    private fun setupCutoffFrequencies(dp: DynamicsProcessing) {
        val preCutoffs = floatArrayOf(45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f)
        for (i in EQ_FREQUENCIES_HZ.indices) {
            val band = dp.getPreEqBandByChannelIndex(0, i)
            band.cutoffFrequency = preCutoffs[i]
            band.isEnabled = true
            dp.setPreEqBandAllChannelsTo(i, band)
        }

        // 3-band compressor: low (body), mid (vocals), high (bleed control)
        val mbcCutoffs = floatArrayOf(220f, 2200f, 20000f)
        for (i in mbcCutoffs.indices) {
            val mbc = dp.getMbcBandByChannelIndex(0, i)
            mbc.cutoffFrequency = mbcCutoffs[i]
            mbc.isEnabled = true
            mbc.attackTime = if (i == 2) 3f else 12f
            mbc.releaseTime = if (i == 2) 60f else 160f
            mbc.noiseGateThreshold = -90f
            mbc.expanderRatio = 1f
            dp.setMbcBandAllChannelsTo(i, mbc)
        }
    }

    fun applyState(state: AudioUiState) {
        ensureInitialized()
        val active = state.engineEnabled
        val effective = state.effectiveGainsDb

        dynamics?.let { dp ->
            runCatching {
                dp.enabled = active
                for (i in effective.indices) {
                    val band = dp.getPreEqBandByChannelIndex(0, i)
                    band.isEnabled = active
                    band.gain = if (active) effective[i] else 0f
                    dp.setPreEqBandAllChannelsTo(i, band)
                }

                // Multi-band compressor tightens highs more aggressively as Shield increases
                val highRatio = when (state.shieldMode.shortCode) {
                    "03" -> 4.5f
                    "02" -> 3.0f
                    "01" -> 1.8f
                    else -> 1.2f
                }
                val highThresh = when (state.shieldMode.shortCode) {
                    "03" -> -24f
                    "02" -> -18f
                    "01" -> -12f
                    else -> -6f
                }

                val lowBand = dp.getMbcBandByChannelIndex(0, 0).apply {
                    threshold = -16f
                    ratio = 1.6f
                    preGain = 0f
                    postGain = if (active && state.shieldMode.shortCode != "00") 1.5f else 0f
                }
                val midBand = dp.getMbcBandByChannelIndex(0, 1).apply {
                    threshold = -18f
                    ratio = if (state.shieldMode.shortCode == "03") 2.4f else 1.8f
                    preGain = 0f
                    postGain = if (active && state.shieldMode.shortCode != "00") 1.0f else 0f
                }
                val highBand = dp.getMbcBandByChannelIndex(0, 2).apply {
                    threshold = highThresh
                    ratio = highRatio
                    preGain = 0f
                    postGain = state.shieldMode.leakReductionDb * 0.15f
                }
                dp.setMbcBandAllChannelsTo(0, lowBand)
                dp.setMbcBandAllChannelsTo(1, midBand)
                dp.setMbcBandAllChannelsTo(2, highBand)

                // Limiter enforces the strictest ceiling of user limit vs Shield mode limit
                val targetCeiling = minOf(state.volumeCeilingDb, state.shieldMode.ceilingDb)
                val limiter = dp.getLimiterByChannelIndex(0).apply {
                    isEnabled = active
                    attackTime = 1.5f
                    releaseTime = 45f
                    ratio = 10f
                    threshold = targetCeiling
                    postGain = 0f
                }
                dp.setLimiterAllChannelsTo(limiter)
            }
        }

        fallbackEq?.let { eq ->
            runCatching {
                eq.enabled = active
                val range = eq.bandLevelRange
                val numBands = eq.numberOfBands.toInt()
                for (b in 0 until numBands) {
                    val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                    val nearestIdx = EQ_FREQUENCIES_HZ.indices.minByOrNull {
                        abs(EQ_FREQUENCIES_HZ[it] - centerHz)
                    } ?: 0
                    val targetMb = (effective[nearestIdx] * 100f).toInt()
                        .coerceIn(range[0].toInt(), range[1].toInt())
                    eq.setBandLevel(b.toShort(), if (active) targetMb.toShort() else 0)
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = active && state.bassBoostPercent > 0
                if (bb.strengthSupported) {
                    bb.setStrength((state.bassBoostPercent * 10).coerceIn(0, 1000).toShort())
                }
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                val strength = if (state.monoDownmixRequested) 0 else state.spatialWidthPercent * 10
                virt.enabled = active && strength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(strength.coerceIn(0, 1000).toShort())
                }
            }
        }

        loudnessEnhancer?.let { le ->
            runCatching {
                val gainMb = if (active && state.shieldMode.shortCode != "00") 150 else 0
                le.enabled = active
                le.setTargetGain(gainMb)
            }
        }
    }

    fun release() {
        runCatching { dynamics?.release() }
        runCatching { fallbackEq?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamics = null
        fallbackEq = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
