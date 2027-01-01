package com.example

import com.example.glyph.GlyphFunctionCurve
import com.example.glyph.GlyphMatrixRenderer
import com.example.ui.containsVariableX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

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
    fun `powers roots and arbitrary base logarithms work`() {
        assertEquals(8.0, MathEngine.evaluateOnce("2^3", AngleMode.RAD), 1e-9)
        assertEquals(9.0, MathEngine.evaluateOnce("3²", AngleMode.RAD), 1e-9)
        assertEquals(27.0, MathEngine.evaluateOnce("3³", AngleMode.RAD), 1e-9)
        assertEquals(0.25, MathEngine.evaluateOnce("4⁻¹", AngleMode.RAD), 1e-9)
        assertEquals(512.0, MathEngine.evaluateOnce("2^3^2", AngleMode.RAD), 1e-9)
        assertEquals(-2.0, MathEngine.evaluateOnce("∛(-8)", AngleMode.RAD), 1e-9)
        assertEquals(-2.0, MathEngine.evaluateOnce("root(3, -8)", AngleMode.RAD), 1e-9)
        assertEquals(3.0, MathEngine.evaluateOnce("log(2, 8)", AngleMode.RAD), 1e-9)
        assertEquals(5.0, MathEngine.evaluateOnce("log2(32)", AngleMode.RAD), 1e-9)
        assertEquals(2.0, MathEngine.evaluateOnce("log(100)", AngleMode.RAD), 1e-9)
    }

    @Test
    fun `factorial combinatorics percent and ans work`() {
        assertEquals(120.0, MathEngine.evaluateOnce("5!", AngleMode.RAD), 1e-9)
        assertEquals(64.0, MathEngine.evaluateOnce("2^3!", AngleMode.RAD), 1e-9)
        assertEquals(10.0, MathEngine.evaluateOnce("ncr(5, 2)", AngleMode.RAD), 1e-9)
        assertEquals(20.0, MathEngine.evaluateOnce("npr(5, 2)", AngleMode.RAD), 1e-9)
        assertEquals(6.0, MathEngine.evaluateOnce("gcd(18, 24)", AngleMode.RAD), 1e-9)
        assertEquals(72.0, MathEngine.evaluateOnce("lcm(18, 24)", AngleMode.RAD), 1e-9)
        assertEquals(0.5, MathEngine.evaluateOnce("50%", AngleMode.RAD), 1e-9)
        assertEquals(1.0, MathEngine.evaluateOnce("10 % 3", AngleMode.RAD), 1e-9)
        assertEquals(15.0, MathEngine.evaluateOnce("ans + 5", AngleMode.RAD, ans = 10.0), 1e-9)
        assertFalse(containsVariableX("exp(2)"))
        assertFalse(containsVariableX("max(1, 2)"))
        assertTrue(containsVariableX("2x + 1"))
    }

    @Test
    fun `fraction converter finds reduced and mixed fractions`() {
        val sum = MathEngine.evaluateOnce("1/2 + 1/3", AngleMode.RAD)
        val frac = FractionConverter.toFraction(sum)
        assertNotNull(frac)
        assertEquals("5/6", frac!!.toSimpleString())

        val mixed = FractionConverter.toFraction(2.5)
        assertNotNull(mixed)
        assertEquals("5/2", mixed!!.toSimpleString())
        assertEquals("2 1/2", mixed.toMixedString())
    }

    @Test
    fun `newton solver solves equations and scans multiple roots`() {
        val sqrt2 = NewtonSolver.solve("x^2 - 2", initialGuess = 1.0)
        assertTrue(sqrt2 is NewtonResult.Converged)
        assertEquals(sqrt(2.0), (sqrt2 as NewtonResult.Converged).root, 1e-8)
        assertTrue(sqrt2.steps.isNotEmpty())

        val dottie = NewtonSolver.solve("cos(x) = x", initialGuess = 0.7)
        assertTrue(dottie is NewtonResult.Converged)
        assertEquals(0.7390851332, (dottie as NewtonResult.Converged).root, 1e-7)

        val logEq = NewtonSolver.solve("ln(x) + x - 3 = 0", initialGuess = 2.0)
        assertTrue(logEq is NewtonResult.Converged)
        assertEquals(2.2079400315, (logEq as NewtonResult.Converged).root, 1e-7)

        val roots = NewtonSolver.findMultipleRoots("x^2 - 4").getOrThrow()
        assertEquals(2, roots.size)
        assertEquals(-2.0, roots[0], 1e-6)
        assertEquals(2.0, roots[1], 1e-6)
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
