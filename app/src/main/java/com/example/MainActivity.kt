package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppTab
import com.example.ui.CalcHistoryItem
import com.example.ui.CalculatorScreen
import com.example.ui.GraphFunction
import com.example.ui.GraphingScreen
import com.example.ui.NewtonSolverSheet
import com.example.ui.PreviewEvaluation
import com.example.ui.containsVariableX
import com.example.ui.evaluatePreview
import com.example.ui.formatNumber
import com.example.ui.theme.GraphPalette
import com.example.ui.theme.NothingGraphTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        setContent {
            NothingGraphTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NothingGraphApp()
                }
            }
        }
    }
}

@Composable
fun NothingGraphApp() {
    val colorScheme = MaterialTheme.colorScheme
    val containsXHint = stringResource(R.string.status_contains_x_plot)
    val undefinedLabel = stringResource(R.string.status_undefined)
    val errorFallback = stringResource(R.string.status_error)

    var currentTab by remember { mutableStateOf(AppTab.CALC) }
    var angleMode by remember { mutableStateOf(AngleMode.RAD) }

    var calcExpr by remember { mutableStateOf("") }
    var calcPreview by remember { mutableStateOf(PreviewEvaluation(displayText = "0", numericValue = 0.0)) }
    var calcHistory by remember { mutableStateOf(listOf<CalcHistoryItem>()) }
    var ansValue by remember { mutableDoubleStateOf(0.0) }
    var showAsFraction by remember { mutableStateOf(false) }

    var showNewtonSheet by remember { mutableStateOf(false) }
    var newtonSeedEquation by remember { mutableStateOf("") }

    var functions by remember {
        mutableStateOf(
            listOf(
                GraphFunction(0, "sin(x)", GraphPalette[0], true),
                GraphFunction(1, "0.2*x^2 - 2", GraphPalette[1], true)
            )
        )
    }
    var activeFnIndex by remember { mutableIntStateOf(0) }

    BackHandler(enabled = currentTab == AppTab.GRAPH && !showNewtonSheet) {
        currentTab = AppTab.CALC
    }

    fun updateCalcExpr(newExpr: String, mode: AngleMode = angleMode, ans: Double = ansValue) {
        calcExpr = newExpr
        calcPreview = evaluatePreview(newExpr, mode, ans, containsXHint, undefinedLabel)
    }

    fun plotExpression(exprToPlot: String) {
        val cleaned = exprToPlot.ifBlank { "x^2" }
        val updated = functions.toMutableList()
        val idx = activeFnIndex.coerceIn(0, updated.lastIndex)
        updated[idx] = updated[idx].copy(expression = cleaned, visible = true)
        functions = updated
        currentTab = AppTab.GRAPH
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopModeBar(
            currentTab = currentTab,
            angleMode = angleMode,
            onTabSelect = { currentTab = it },
            onToggleAngle = {
                val nextMode = if (angleMode == AngleMode.RAD) AngleMode.DEG else AngleMode.RAD
                angleMode = nextMode
                if (calcExpr.isNotBlank()) {
                    calcPreview = evaluatePreview(calcExpr, nextMode, ansValue, containsXHint, undefinedLabel)
                }
            }
        )

        when (currentTab) {
            AppTab.CALC -> CalculatorScreen(
                expr = calcExpr,
                preview = calcPreview,
                history = calcHistory,
                angleMode = angleMode,
                ansValue = ansValue,
                showAsFraction = showAsFraction,
                onToggleFractionMode = { showAsFraction = !showAsFraction },
                onExprChange = { newExpr -> updateCalcExpr(newExpr) },
                onEquals = {
                    if (calcExpr.isNotBlank()) {
                        if (calcExpr.contains("=") || containsVariableX(calcExpr)) {
                            newtonSeedEquation = calcExpr
                            showNewtonSheet = true
                        } else {
                            try {
                                val valNum = MathEngine.evaluateOnce(calcExpr, angleMode, ansValue)
                                val formatted = formatNumber(valNum, undefinedLabel)
                                val frac = FractionConverter.toFraction(valNum)
                                    ?.takeIf { it.isCleanFraction() }
                                    ?.toSimpleString()
                                if (valNum.isFinite()) {
                                    ansValue = valNum
                                }
                                calcHistory = (listOf(CalcHistoryItem(calcExpr, formatted, frac)) + calcHistory).take(25)
                                calcExpr = if (showAsFraction && frac != null) frac else formatted
                                calcPreview = PreviewEvaluation(
                                    displayText = "",
                                    numericValue = valNum,
                                    fractionText = frac
                                )
                            } catch (e: Exception) {
                                calcPreview = PreviewEvaluation(
                                    displayText = e.message ?: errorFallback,
                                    isHintOrError = true
                                )
                            }
                        }
                    }
                },
                onClear = {
                    calcExpr = ""
                    calcPreview = PreviewEvaluation(displayText = "0", numericValue = 0.0)
                },
                onSendToGraph = {
                    plotExpression(calcExpr)
                },
                onOpenNewtonSolver = {
                    newtonSeedEquation = calcExpr
                    showNewtonSheet = true
                }
            )

            AppTab.GRAPH -> GraphingScreen(
                functions = functions,
                activeIndex = activeFnIndex,
                angleMode = angleMode,
                onSelectFunction = { activeFnIndex = it },
                onUpdateActiveExpression = { newExpr ->
                    functions = functions.mapIndexed { idx, fn ->
                        if (idx == activeFnIndex) fn.copy(expression = newExpr) else fn
                    }
                },
                onToggleVisible = { index ->
                    functions = functions.mapIndexed { idx, fn ->
                        if (idx == index) fn.copy(visible = !fn.visible) else fn
                    }
                },
                onAddFunction = {
                    if (functions.size < 4) {
                        val nextId = (functions.maxOfOrNull { it.id } ?: 0) + 1
                        val usedColors = functions.map { it.color }.toSet()
                        val color = GraphPalette.firstOrNull { it !in usedColors }
                            ?: GraphPalette[functions.size % GraphPalette.size]
                        functions = functions + GraphFunction(nextId, "", color, true)
                        activeFnIndex = functions.lastIndex
                    }
                },
                onRemoveFunction = { index ->
                    if (functions.size > 1) {
                        functions = functions.filterIndexed { idx, _ -> idx != index }
                        activeFnIndex = activeFnIndex.coerceIn(0, functions.lastIndex)
                    } else {
                        functions = listOf(functions[0].copy(expression = ""))
                    }
                },
                onSolveEquation = { activeExpr ->
                    newtonSeedEquation = activeExpr
                    showNewtonSheet = true
                }
            )
        }
    }

    if (showNewtonSheet) {
        NewtonSolverSheet(
            initialEquation = newtonSeedEquation,
            angleMode = angleMode,
            ansValue = ansValue,
            onDismiss = { showNewtonSheet = false },
            onUseRootInCalc = { rootStr ->
                val num = rootStr.toDoubleOrNull()
                if (num != null && num.isFinite()) {
                    ansValue = num
                }
                showNewtonSheet = false
                currentTab = AppTab.CALC
                updateCalcExpr(rootStr)
            },
            onPlotEquation = { exprToPlot ->
                showNewtonSheet = false
                plotExpression(exprToPlot)
            }
        )
    }
}

@Composable
private fun TopModeBar(
    currentTab: AppTab,
    angleMode: AngleMode,
    onTabSelect: (AppTab) -> Unit,
    onToggleAngle: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(colorScheme.surface)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(24.dp))
                .padding(3.dp)
        ) {
            TabChip(
                label = stringResource(R.string.tab_calc),
                selected = currentTab == AppTab.CALC,
                testTag = "tab_calc",
                onClick = { onTabSelect(AppTab.CALC) }
            )
            TabChip(
                label = stringResource(R.string.tab_graph),
                selected = currentTab == AppTab.GRAPH,
                testTag = "tab_graph",
                onClick = { onTabSelect(AppTab.GRAPH) }
            )
        }

        Box(
            modifier = Modifier
                .testTag("angle_mode_toggle")
                .clip(RoundedCornerShape(16.dp))
                .background(colorScheme.surface)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
                .clickable { onToggleAngle() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = angleMode.name,
                color = if (angleMode == AngleMode.RAD) colorScheme.primary else colorScheme.onSurface,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun TabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colorScheme.primary else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
    }
}
