package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AngleMode
import com.example.R

private enum class SciCategory { BASIC, POWERS, LOGS, TRIG, FRAC }

private data class SciKey(val label: String, val insert: String, val tag: String = label)

@Composable
fun CalculatorScreen(
    expr: String,
    preview: PreviewEvaluation,
    history: List<CalcHistoryItem>,
    angleMode: AngleMode,
    ansValue: Double,
    showAsFraction: Boolean,
    onToggleFractionMode: () -> Unit,
    onExprChange: (String) -> Unit,
    onEquals: () -> Unit,
    onClear: () -> Unit,
    onSendToGraph: () -> Unit,
    onOpenNewtonSolver: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val errorPrefix = stringResource(R.string.status_error)
    val fracCd = stringResource(R.string.cd_toggle_fraction)
    val newtonCd = stringResource(R.string.cd_open_newton)

    var selectedCategory by remember { mutableStateOf(SciCategory.BASIC) }

    val categoryKeys = remember(selectedCategory) {
        when (selectedCategory) {
            SciCategory.BASIC -> listOf(
                SciKey("x", "x"),
                SciKey("x²", "²", "sqr"),
                SciKey("xʸ", "^", "pow"),
                SciKey("√", "√(", "sqrt"),
                SciKey("ln", "ln("),
                SciKey("log", "log("),
                SciKey("sin", "sin("),
                SciKey("cos", "cos("),
                SciKey("π", "π", "pi"),
                SciKey("e", "e"),
                SciKey("ANS", "ans", "ans")
            )
            SciCategory.POWERS -> listOf(
                SciKey("x²", "²", "sqr"),
                SciKey("x³", "³", "cube"),
                SciKey("xʸ", "^", "pow"),
                SciKey("x⁻¹", "⁻¹", "inv"),
                SciKey("√", "√(", "sqrt"),
                SciKey("∛", "∛(", "cbrt"),
                SciKey("ⁿ√", "root(", "root"),
                SciKey("eˣ", "exp(", "exp"),
                SciKey("10ˣ", "10^(", "ten_pow"),
                SciKey("2ˣ", "2^(", "two_pow"),
                SciKey("pow", "pow(")
            )
            SciCategory.LOGS -> listOf(
                SciKey("ln", "ln("),
                SciKey("lg", "log10(", "log10"),
                SciKey("log₂", "log2(", "log2"),
                SciKey("logₐ", "log(", "log_base"),
                SciKey("log₂(", "log(2,", "log2_pair"),
                SciKey("eˣ", "exp(", "exp"),
                SciKey(",", ",", "comma"),
                SciKey("|x|", "abs(", "abs"),
                SciKey("sgn", "sign(", "sign")
            )
            SciCategory.TRIG -> listOf(
                SciKey("sin", "sin("),
                SciKey("cos", "cos("),
                SciKey("tan", "tan("),
                SciKey("ctg", "ctg("),
                SciKey("sec", "sec("),
                SciKey("csc", "csc("),
                SciKey("asin", "asin("),
                SciKey("acos", "acos("),
                SciKey("atan", "atan("),
                SciKey("sinh", "sinh("),
                SciKey("cosh", "cosh("),
                SciKey("tanh", "tanh("),
                SciKey("deg", "deg("),
                SciKey("rad", "rad(")
            )
            SciCategory.FRAC -> listOf(
                SciKey("a/b", "/", "frac_slash"),
                SciKey("()/( )", "()/()", "frac_template"),
                SciKey(",", ",", "comma"),
                SciKey("!", "!", "fact"),
                SciKey("%", "%", "percent"),
                SciKey("mod", "mod("),
                SciKey("nCr", "ncr(", "ncr"),
                SciKey("nPr", "npr(", "npr"),
                SciKey("НОД", "gcd(", "gcd"),
                SciKey("НОК", "lcm(", "lcm"),
                SciKey("⌊x⌋", "floor(", "floor"),
                SciKey("⌈x⌉", "ceil(", "ceil"),
                SciKey("Γ", "gamma(", "gamma"),
                SciKey("φ", "φ", "phi"),
                SciKey("τ", "τ", "tau"),
                SciKey("=", "=", "equals_sign")
            )
        }
    }

    val primaryResultText = when {
        preview.displayText.isEmpty() -> ""
        preview.isHintOrError -> preview.displayText
        showAsFraction && preview.fractionText != null -> preview.fractionText
        else -> preview.displayText
    }
    val secondaryResultText = when {
        preview.isHintOrError || preview.displayText.isEmpty() -> null
        showAsFraction && preview.fractionText != null -> {
            val mixed = preview.mixedFractionText?.let { " ($it)" } ?: ""
            "≈ ${preview.displayText}$mixed"
        }
        !showAsFraction && preview.fractionText != null -> {
            val mixed = preview.mixedFractionText?.let { " · $it" } ?: ""
            "= ${preview.fractionText}$mixed"
        }
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                reverseLayout = true
            ) {
                items(history) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onExprChange(item.expr) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = item.expr,
                            color = colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                        val histLine = if (showAsFraction && item.fraction != null) {
                            "= ${item.fraction}  (${item.result})"
                        } else if (item.fraction != null) {
                            "= ${item.result}  (${item.fraction})"
                        } else {
                            "= ${item.result}"
                        }
                        Text(
                            text = histLine,
                            color = colorScheme.onSurface.copy(alpha = 0.72f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colorScheme.surface)
                    .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (containsVariableX(expr)) {
                                stringResource(R.string.plot_fx_to_graph)
                            } else {
                                stringResource(R.string.plot_y)
                            },
                            color = colorScheme.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("plot_button")
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    colorScheme.primary.copy(alpha = 0.55f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSendToGraph() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                        Text(
                            text = stringResource(R.string.calc_solve_newton),
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = newtonCd }
                                .testTag("newton_open_button")
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorScheme.surfaceVariant)
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(10.dp))
                                .clickable { onOpenNewtonSolver() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                        Text(
                            text = if (showAsFraction) {
                                stringResource(R.string.calc_fraction_mode)
                            } else {
                                stringResource(R.string.calc_decimal_mode)
                            },
                            color = if (showAsFraction) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = fracCd }
                                .testTag("fraction_mode_toggle")
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (showAsFraction) colorScheme.primary else colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    if (showAsFraction) colorScheme.primary else colorScheme.outline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onToggleFractionMode() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = angleMode.name,
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = expr.ifEmpty { "0" },
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_expression_display")
                )

                if (expr.isNotEmpty() && primaryResultText.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (preview.isHintOrError || primaryResultText.startsWith(errorPrefix)) {
                            primaryResultText
                        } else {
                            "= $primaryResultText"
                        },
                        color = if (showAsFraction && preview.fractionText != null) {
                            colorScheme.primary
                        } else {
                            colorScheme.onSurfaceVariant
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        fontWeight = if (showAsFraction && preview.fractionText != null) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_result_display")
                    )
                }
                if (expr.isNotEmpty() && secondaryResultText != null) {
                    Text(
                        text = secondaryResultText,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_secondary_result_display")
                    )
                } else if (expr.isEmpty() && ansValue != 0.0) {
                    Text(
                        text = stringResource(R.string.calc_ans_label, formatNumber(ansValue)),
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onExprChange("ans") }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Scientific category selector pills
            val categories = listOf(
                SciCategory.BASIC to stringResource(R.string.calc_cat_basic),
                SciCategory.POWERS to stringResource(R.string.calc_cat_powers),
                SciCategory.LOGS to stringResource(R.string.calc_cat_logs),
                SciCategory.TRIG to stringResource(R.string.calc_cat_trig),
                SciCategory.FRAC to stringResource(R.string.calc_cat_frac)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                categories.forEach { (cat, label) ->
                    val selected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sci_cat_${cat.name.lowercase()}")
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colorScheme.primary else colorScheme.surface)
                            .border(
                                1.dp,
                                if (selected) colorScheme.primary else colorScheme.outline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Scrollable function strip for selected category
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                items(categoryKeys) { key ->
                    Box(
                        modifier = Modifier
                            .testTag("sci_key_${key.tag}")
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.surfaceVariant)
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable {
                                val nextExpr = if (key.insert == "()/()" && expr.isNotEmpty() && expr.last().isDigit()) {
                                    "$expr/("
                                } else {
                                    expr + key.insert
                                }
                                onExprChange(nextExpr)
                            }
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = key.label,
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            val rows = listOf(
                listOf("C", "(", ")", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "−"),
                listOf("1", "2", "3", "+"),
                listOf("0", ".", "⌫", "=")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        row.forEach { key ->
                            val isEquals = key == "="
                            val isClear = key == "C"
                            val isOp = key in listOf("÷", "×", "−", "+", "(", ")")
                            val bgColor = when {
                                isEquals -> colorScheme.primary
                                isClear -> colorScheme.surfaceVariant
                                isOp -> colorScheme.surfaceVariant
                                else -> colorScheme.surface
                            }
                            val txtColor = when {
                                isEquals -> colorScheme.onPrimary
                                isClear -> colorScheme.primary
                                isOp -> colorScheme.primary
                                else -> colorScheme.onSurface
                            }

                            Box(
                                modifier = Modifier
                                    .testTag("calc_key_$key")
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(bgColor)
                                    .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                                    .clickable {
                                        when (key) {
                                            "C" -> onClear()
                                            "⌫" -> if (expr.isNotEmpty()) onExprChange(expr.dropLast(1))
                                            "=" -> onEquals()
                                            else -> onExprChange(expr + key)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    color = txtColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
