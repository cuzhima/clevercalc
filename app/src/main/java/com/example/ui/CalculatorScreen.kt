package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AngleMode
import com.example.R

@Composable
fun CalculatorScreen(
    expr: String,
    result: String,
    history: List<CalcHistoryItem>,
    angleMode: AngleMode,
    onExprChange: (String) -> Unit,
    onEquals: () -> Unit,
    onClear: () -> Unit,
    onSendToGraph: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val errorPrefix = stringResource(R.string.status_error)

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
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = item.expr,
                            color = colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "= ${item.result}",
                            color = colorScheme.onSurface.copy(alpha = 0.7f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 16.sp,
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
                    .padding(16.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (expr.contains("x", ignoreCase = true)) {
                            stringResource(R.string.plot_fx_to_graph)
                        } else {
                            stringResource(R.string.plot_y)
                        },
                        color = colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .testTag("plot_button")
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.dp,
                                colorScheme.primary.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSendToGraph() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Text(
                        text = angleMode.name,
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = expr.ifEmpty { "0" },
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_expression_display")
                )
                if (result.isNotEmpty() && expr.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (result.startsWith(errorPrefix) || result.contains("x")) {
                            result
                        } else {
                            "= $result"
                        },
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_result_display")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val sciButtons = listOf("sin(", "cos(", "tan(", "ln(", "√(", "π", "e", "x", "^")
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                items(sciButtons) { token ->
                    Box(
                        modifier = Modifier
                            .testTag("sci_key_${token.removeSuffix("(")}")
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.surfaceVariant)
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { onExprChange(expr + token) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = token.removeSuffix("("),
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(bgColor)
                                    .border(1.dp, colorScheme.outline, RoundedCornerShape(22.dp))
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
                                    fontSize = 22.sp,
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
