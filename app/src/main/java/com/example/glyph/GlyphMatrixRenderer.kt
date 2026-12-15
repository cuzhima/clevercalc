package com.example.glyph

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class GlyphFunctionCurve(
    val evaluator: (Double) -> Double,
    val isPrimary: Boolean
)

/**
 * Renders mathematical functions and axes onto the circular LED grid
 * of the Nothing Phone (3) Glyph Matrix (25×25 logical grid, ~489 circular LEDs).
 */
object GlyphMatrixRenderer {

    const val DEFAULT_MATRIX_SIZE = 25

    fun isInsideCircleMask(col: Int, row: Int, size: Int = DEFAULT_MATRIX_SIZE): Boolean {
        val center = (size - 1) / 2.0
        val radius = center + 0.35
        return hypot(col - center, row - center) <= radius
    }

    /**
     * Renders the visible viewport into a flat [size * size] brightness array with values 0..255.
     */
    fun renderGraphFrame(
        curves: List<GlyphFunctionCurve>,
        centerX: Double,
        centerY: Double,
        halfSpan: Double,
        showAxes: Boolean = true,
        tracePoint: Pair<Double, Double>? = null,
        size: Int = DEFAULT_MATRIX_SIZE
    ): IntArray {
        val pixels = IntArray(size * size)
        if (size <= 1 || !halfSpan.isFinite() || halfSpan <= 0.0) return pixels

        val minX = centerX - halfSpan
        val maxX = centerX + halfSpan
        val minY = centerY - halfSpan
        val maxY = centerY + halfSpan
        val span = maxX - minX

        fun setPixel(col: Int, row: Int, brightness: Int) {
            if (col !in 0 until size || row !in 0 until size) return
            if (!isInsideCircleMask(col, row, size)) return
            val idx = row * size + col
            pixels[idx] = max(pixels[idx], brightness.coerceIn(0, 255))
        }

        fun mathYToRow(my: Double): Double {
            return (maxY - my) / span * (size - 1)
        }

        fun mathXToCol(mx: Double): Double {
            return (mx - minX) / span * (size - 1)
        }

        // 1. Subtle coordinate axes
        if (showAxes) {
            val axisBrightness = 42
            if (0.0 in minX..maxX) {
                val axisCol = mathXToCol(0.0).roundToInt()
                for (r in 0 until size) {
                    setPixel(axisCol, r, axisBrightness)
                }
            }
            if (0.0 in minY..maxY) {
                val axisRow = mathYToRow(0.0).roundToInt()
                for (c in 0 until size) {
                    setPixel(c, axisRow, axisBrightness)
                }
            }
        }

        // 2. Render secondary functions first, then primary active function on top
        val orderedCurves = curves.sortedBy { if (it.isPrimary) 1 else 0 }
        val jumpLimit = span * 1.4
        val subSamples = 4

        for (curve in orderedCurves) {
            val peakBrightness = if (curve.isPrimary) 255 else 135
            var prevRow: Int? = null
            var prevMathY = 0.0

            for (col in 0 until size) {
                var colMinRow = Int.MAX_VALUE
                var colMaxRow = Int.MIN_VALUE
                var colCenterMathY = Double.NaN
                var anyValid = false

                for (sub in 0 until subSamples) {
                    val frac = (col + (sub + 0.5) / subSamples - 0.5) / (size - 1).toDouble()
                    val mx = minX + frac * span
                    val my = try {
                        curve.evaluator(mx)
                    } catch (_: Exception) {
                        Double.NaN
                    }

                    if (my.isFinite()) {
                        val row = mathYToRow(my).roundToInt()
                        if (row in -size..(size * 2)) {
                            colMinRow = min(colMinRow, row)
                            colMaxRow = max(colMaxRow, row)
                            if (sub == subSamples / 2 || colCenterMathY.isNaN()) {
                                colCenterMathY = my
                            }
                            anyValid = true
                        }
                    }
                }

                if (anyValid && colCenterMathY.isFinite()) {
                    val isDiscontinuity = prevRow != null && abs(colCenterMathY - prevMathY) > jumpLimit
                    val drawFrom = if (prevRow != null && !isDiscontinuity) {
                        min(prevRow, colMinRow)
                    } else {
                        colMinRow
                    }
                    val drawTo = if (prevRow != null && !isDiscontinuity) {
                        max(prevRow, colMaxRow)
                    } else {
                        colMaxRow
                    }

                    val clampedStart = drawFrom.coerceIn(0, size - 1)
                    val clampedEnd = drawTo.coerceIn(0, size - 1)
                    if (drawFrom < size && drawTo >= 0) {
                        for (r in clampedStart..clampedEnd) {
                            setPixel(col, r, peakBrightness)
                        }
                    }

                    prevRow = ((colMinRow + colMaxRow) / 2)
                    prevMathY = colCenterMathY
                } else {
                    prevRow = null
                }
            }
        }

        // 3. Highlight active TRACE crosshair marker
        if (tracePoint != null) {
            val (tx, ty) = tracePoint
            if (tx.isFinite() && ty.isFinite()) {
                val tc = mathXToCol(tx).roundToInt()
                val tr = mathYToRow(ty).roundToInt()
                if (tc in 0 until size && tr in 0 until size) {
                    setPixel(tc, tr, 255)
                    setPixel(tc - 1, tr, 150)
                    setPixel(tc + 1, tr, 150)
                    setPixel(tc, tr - 1, 150)
                    setPixel(tc, tr + 1, 150)
                }
            }
        }

        return pixels
    }

    fun toMatrixBitmap(
        pixels255: IntArray,
        size: Int = DEFAULT_MATRIX_SIZE,
        brightnessPercent: Int = 100
    ): Bitmap {
        val factor = brightnessPercent.coerceIn(10, 100) / 100f
        val argb = IntArray(size * size) { i ->
            val v = (pixels255.getOrElse(i) { 0 } * factor).roundToInt().coerceIn(0, 255)
            Color.rgb(v, v, v)
        }
        return Bitmap.createBitmap(argb, size, size, Bitmap.Config.ARGB_8888)
    }

    fun toHardwarePwmArray(
        pixels255: IntArray,
        brightnessPercent: Int = 100,
        maxHardwareLevel: Int = 4095
    ): IntArray {
        val factor = (brightnessPercent.coerceIn(10, 100) / 100.0) * (maxHardwareLevel / 255.0)
        return IntArray(pixels255.size) { i ->
            (pixels255[i] * factor).roundToInt().coerceIn(0, maxHardwareLevel)
        }
    }
}
