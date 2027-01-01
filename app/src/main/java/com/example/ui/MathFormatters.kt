package com.example.ui

import androidx.compose.ui.graphics.Color
import com.example.AngleMode
import com.example.FractionConverter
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
    val result: String,
    val fraction: String? = null
)

enum class AppTab { CALC, GRAPH }

data class PreviewEvaluation(
    val displayText: String,
    val numericValue: Double? = null,
    val fractionText: String? = null,
    val mixedFractionText: String? = null,
    val isHintOrError: Boolean = false
)

fun evaluatePreview(
    expr: String,
    angleMode: AngleMode,
    ansValue: Double,
    containsXHint: String,
    undefinedLabel: String
): PreviewEvaluation {
    if (expr.isBlank()) {
        return PreviewEvaluation(displayText = "0", numericValue = 0.0)
    }
    if (containsVariableX(expr)) {
        return PreviewEvaluation(displayText = containsXHint, isHintOrError = true)
    }
    return try {
        val value = MathEngine.evaluateOnce(expr, angleMode, ansValue)
        val frac = FractionConverter.toFraction(value)
        PreviewEvaluation(
            displayText = formatNumber(value, undefinedLabel),
            numericValue = value,
            fractionText = frac?.takeIf { it.isCleanFraction() }?.toSimpleString(),
            mixedFractionText = frac?.takeIf { it.isCleanFraction() }?.toMixedString()
        )
    } catch (_: Exception) {
        PreviewEvaluation(displayText = "")
    }
}

fun containsVariableX(expr: String): Boolean {
    // Detect standalone identifier `x` so words like `exp(` or `max(` are not confused with variable x
    val regex = Regex("(?<![a-zA-Z])x(?![a-zA-Z])", RegexOption.IGNORE_CASE)
    return regex.containsMatchIn(expr)
}

fun formatNumber(value: Double, undefinedLabel: String = "Не определено"): String {
    if (value.isNaN()) return undefinedLabel
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    if (abs(value) < 1e-12) return "0"
    val roundedLong = value.roundToLong()
    if (abs(value - roundedLong) < 1e-9 && abs(value) < 1e14) {
        return roundedLong.toString()
    }
    if (abs(value) >= 1e12 || abs(value) < 1e-6) {
        return String.format(Locale.US, "%.6e", value)
    }
    return String.format(Locale.US, "%.8f", value)
        .trimEnd('0')
        .trimEnd('.')
}

fun formatCompactNumber(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    if (abs(value) < 1e-13) return "0"
    if (abs(value) >= 1e6 || abs(value) < 1e-4) {
        return String.format(Locale.US, "%.2e", value)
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
