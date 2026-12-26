package app.silentglyph

import app.silentglyph.audio.VoiceBandFilter
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.*
import org.junit.Test

class VoiceBandFilterTest {
    private fun response(frequency: Double): Double {
        val filter = VoiceBandFilter()
        var power = 0.0
        for (i in 0 until 16_000) {
            val out = filter.process((0.2 * sin(2 * PI * frequency * i / 16_000)).toFloat())
            assertTrue(out.isFinite())
            if (i >= 8000) power += out * out
        }
        return sqrt(power / 8000)
    }

    @Test fun preservesVoiceAndAttenuatesRumbleAndHighFrequencyNoise() {
        val voice = response(1000.0)
        assertTrue("Voice must survive without amplification", voice in 0.12..0.15)
        assertTrue("Low rumble must be attenuated", response(60.0) < voice * 0.1)
        assertTrue("High frequencies must be attenuated", response(6500.0) < voice * 0.15)
    }

    @Test fun cutoffFrequenciesAreNearMinusThreeDb() {
        val mid = response(1000.0)
        assertTrue(response(250.0) / mid in 0.65..0.76)
        assertTrue(response(3400.0) / mid in 0.65..0.76)
    }

    @Test fun silenceDoesNotGenerateNoiseOrDc() {
        val filter = VoiceBandFilter()
        repeat(32_000) { assertEquals(0f, filter.process(0f), 0f) }
    }
}
