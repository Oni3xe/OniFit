package com.oni3xe.oniganic

import com.oni3xe.chromekit.theme.ChromekitTokens
import com.oni3xe.oniganic.data.RecoveryLevel
import com.oni3xe.oniganic.ui.PULSE_MS
import com.oni3xe.oniganic.ui.fillAlpha
import com.oni3xe.oniganic.ui.glow
import com.oni3xe.oniganic.ui.heatGradient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseGradientTest {
    @Test fun redGlowsSlowlyOnAThreeSecondSine() {
        assertEquals(3000, PULSE_MS)
        assertEquals(0f, glow(0f), 1e-6f)
        assertEquals(1f, glow(0.5f), 1e-6f)
        assertEquals(glow(0.25f), glow(0.75f), 1e-6f) // symmetric: brighter, then dimmer
        val bright = fillAlpha(RecoveryLevel.RED, -1f, 0.5f)
        val dim = fillAlpha(RecoveryLevel.RED, -1f, 0f)
        assertTrue(bright > dim + 0.3f)
        // Smooth: no jumps between neighbouring frames (no fast blink).
        val steps = (0..100).map { fillAlpha(RecoveryLevel.RED, -1f, it / 100f) }
        assertTrue(steps.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 0.02f })
    }

    @Test fun recoveryGradientEndsGreen() {
        val c = ChromekitTokens.colors
        assertEquals(c.warning, heatGradient(c, 0f))
        assertEquals(c.gold, heatGradient(c, 0.5f))
        assertEquals(c.green, heatGradient(c, 1f))
        assertEquals(c.green, heatGradient(c, 1.4f))
    }
}
