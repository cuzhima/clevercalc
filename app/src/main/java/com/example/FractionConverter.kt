package com.example

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

data class FractionValue(
    val numerator: Long,
    val denominator: Long
) {
    fun toSimpleString(): String = if (denominator == 1L) {
        numerator.toString()
    } else {
        "$numerator/$denominator"
    }

    fun toMixedString(): String? {
        if (denominator <= 1L) return null
        val absNum = abs(numerator)
        if (absNum <= denominator) return null
        val whole = numerator / denominator
        val rem = absNum % denominator
        return if (rem == 0L) whole.toString() else "$whole $rem/$denominator"
    }

    fun isCleanFraction(): Boolean = denominator in 2L..1000L
}

object FractionConverter {

    /**
     * Converts a finite double to a reduced rational approximation p/q using continued fractions.
     * Returns null when the value is non-finite, too large, or cannot be approximated closely.
     */
    fun toFraction(
        value: Double,
        maxDenominator: Long = 10_000L,
        tolerance: Double = 1e-9
    ): FractionValue? {
        if (!value.isFinite()) return null
        if (abs(value) > 1e9) return null
        if (abs(value) < tolerance) return FractionValue(0L, 1L)

        val sign = if (value < 0) -1L else 1L
        val target = abs(value)

        var x = target
        var h1 = 1L
        var h2 = 0L
        var k1 = 0L
        var k2 = 1L

        for (step in 0 until 64) {
            val a = floor(x)
            if (a > Long.MAX_VALUE / 4.0) break
            val ai = a.toLong()

            val h = try {
                Math.addExact(Math.multiplyExact(ai, h1), h2)
            } catch (_: ArithmeticException) {
                break
            }
            val k = try {
                Math.addExact(Math.multiplyExact(ai, k1), k2)
            } catch (_: ArithmeticException) {
                break
            }

            if (k > maxDenominator) break

            h2 = h1
            h1 = h
            k2 = k1
            k1 = k

            val approx = h1.toDouble() / k1.toDouble()
            if (abs(target - approx) <= tolerance * maxOf(1.0, target)) {
                val g = gcd(abs(h1), abs(k1))
                return FractionValue(sign * (h1 / g), k1 / g)
            }

            val frac = x - a
            if (frac < 1e-12) break
            x = 1.0 / frac
        }

        // Check nearest integer fallback
        val rounded = target.roundToLong()
        if (abs(target - rounded) <= tolerance * maxOf(1.0, target)) {
            return FractionValue(sign * rounded, 1L)
        }

        return null
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = a
        var y = b
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0L) 1L else x
    }
}
