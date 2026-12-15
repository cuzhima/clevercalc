package com.example

import com.example.glyph.GlyphFunctionCurve
import com.example.glyph.GlyphMatrixRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class ExampleUnitTest {

    @Test
    fun `evaluate quadratic expression without stack overflow`() {
        val fn = MathEngine.compile("0.2*x^2 - 2", AngleMode.RAD)
        assertEquals(-2.0, fn(0.0), 1e-9)
        assertEquals(3.0, fn(5.0), 1e-9)
    }

    @Test
    fun `implicit multiplication with pi and sqrt works`() {
        val fnPi = MathEngine.compile("πx", AngleMode.RAD)
        assertEquals(2.0 * PI, fnPi(2.0), 1e-9)

        val fnSqrt = MathEngine.compile("2√(x)", AngleMode.RAD)
        assertEquals(6.0, fnSqrt(9.0), 1e-9)
    }

    @Test
    fun `trig respects angle mode`() {
        assertEquals(1.0, MathEngine.evaluateOnce("sin(90)", AngleMode.DEG), 1e-9)
        assertEquals(1.0, MathEngine.evaluateOnce("sin(π/2)", AngleMode.RAD), 1e-9)
    }

    @Test
    fun `glyph matrix renderer produces 625 circular masked pixels for sin x`() {
        val sinFn = MathEngine.compile("sin(x)", AngleMode.RAD)
        val pixels = GlyphMatrixRenderer.renderGraphFrame(
            curves = listOf(GlyphFunctionCurve(sinFn, isPrimary = true)),
            centerX = 0.0,
            centerY = 0.0,
            halfSpan = 4.0,
            showAxes = true,
            tracePoint = 0.0 to 0.0
        )

        assertEquals(625, pixels.size)
        // Corners must be outside the circular Nothing Phone (3) matrix mask
        assertFalse(GlyphMatrixRenderer.isInsideCircleMask(0, 0))
        assertEquals(0, pixels[0])
        assertEquals(0, pixels[24])
        assertEquals(0, pixels[624])
        // Center pixel (12, 12) lies on sin(0) = 0 and must be at full brightness
        assertEquals(255, pixels[12 * 25 + 12])

        val pwm = GlyphMatrixRenderer.toHardwarePwmArray(pixels, brightnessPercent = 50)
        assertEquals(625, pwm.size)
        assertTrue(pwm[12 * 25 + 12] in 2040..2055)
    }
}
