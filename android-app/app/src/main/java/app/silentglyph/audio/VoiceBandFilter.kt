package app.silentglyph.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Two Butterworth biquads, with cutoffs expressed in Hz rather than opaque smoothing constants. */
internal class VoiceBandFilter(sampleRate: Int = 16_000) {
    private val highPass = Biquad(sampleRate, 250.0, highPass = true)
    private val lowPass = Biquad(sampleRate, 3400.0, highPass = false)
    fun process(sample: Float): Float = lowPass.process(highPass.process(sample.toDouble())).toFloat()

    private class Biquad(sampleRate: Int, cutoff: Double, highPass: Boolean) {
        private val omega = 2 * PI * cutoff / sampleRate
        private val alpha = sin(omega) / sqrt(2.0)
        private val a0 = 1 + alpha
        private val a1 = -2 * cos(omega) / a0
        private val a2 = (1 - alpha) / a0
        private val b0 = (if (highPass) 1 + cos(omega) else 1 - cos(omega)) / (2 * a0)
        private val b1 = (if (highPass) -(1 + cos(omega)) else 1 - cos(omega)) / a0
        private val b2 = b0
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0
        fun process(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
    }
}
