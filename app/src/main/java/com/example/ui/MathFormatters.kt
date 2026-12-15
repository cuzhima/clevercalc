package com.example.ui

import androidx.compose.ui.graphics.Color
import com.example.AngleMode
import com.example.MathEngine
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.roundToLong

data class GraphFunction(
    val id: Int,
    val expression: String,
    val color: Color,
    val visible: Boolean = true
)

data class CalcHistoryItem(
    val expr: String,
    val result: String
)

enum class AppTab { CALC, GRAPH }

fun tryEvaluatePreview(
    expr: String,
    angleMode: AngleMode,
    containsXHint: String,
    undefinedLabel: String
): String {
    if (expr.isBlank()) return "0"
    if (expr.contains("x", ignoreCase = true)) return containsXHint
    return try {
        val value = MathEngine.evaluateOnce(expr, angleMode)
        formatNumber(value, undefinedLabel)
    } catch (_: Exception) {
        ""
    }
}

fun formatNumber(value: Double, undefinedLabel: String = "Не определено"): String {
    if (value.isNaN()) return undefinedLabel
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    if (abs(value) < 1e-12) return "0"
    val roundedLong = value.roundToLong()
    if (abs(value - roundedLong) < 1e-9 && abs(value) < 1e14) {
        return roundedLong.toString()
    }
    return String.format(Locale.US, "%.6f", value)
        .trimEnd('0')
        .trimEnd('.')
}

fun formatGridLabel(value: Double, step: Double): String {
    return if (step >= 1.0) {
        value.roundToLong().toString()
    } else {
        val decimals = ceil(-log10(step)).toInt().coerceIn(1, 4)
        String.format(Locale.US, "%.${decimals}f", value)
            .trimEnd('0')
            .trimEnd('.')
    }
}
