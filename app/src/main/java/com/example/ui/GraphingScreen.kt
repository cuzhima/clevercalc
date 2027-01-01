package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AngleMode
import com.example.MathEngine
import com.example.R
import com.example.glyph.GlyphFunctionCurve
import com.example.glyph.GlyphHardwareState
import com.example.glyph.GlyphMatrixController
import com.example.glyph.GlyphMatrixRenderer
import com.example.ui.theme.NothingAxisLine
import com.example.ui.theme.NothingGridDot
import com.example.ui.theme.NothingGridLine
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun GraphingScreen(
    functions: List<GraphFunction>,
    activeIndex: Int,
    angleMode: AngleMode,
    onSelectFunction: (Int) -> Unit,
    onUpdateActiveExpression: (String) -> Unit,
    onToggleVisible: (Int) -> Unit,
    onAddFunction: () -> Unit,
    onRemoveFunction: (Int) -> Unit,
    onSolveEquation: (String) -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    var centerX by remember { mutableDoubleStateOf(0.0) }
    var centerY by remember { mutableDoubleStateOf(0.0) }
    var scale by remember { mutableFloatStateOf(70f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    var traceMode by remember { mutableStateOf(false) }
    var traceX by remember { mutableDoubleStateOf(0.0) }
    var showKeypad by remember { mutableStateOf(true) }

    var glyphEnabled by remember { mutableStateOf(false) }
    var glyphShowAxes by remember { mutableStateOf(true) }
    var glyphBrightness by remember { mutableIntStateOf(100) }

    val glyphController = remember(context) { GlyphMatrixController(context) }
    val glyphHardwareState by glyphController.state.collectAsStateWithLifecycle()

    DisposableEffect(glyphController) {
        onDispose {
            glyphController.disconnect()
        }
    }

    LaunchedEffect(glyphEnabled) {
        if (glyphEnabled) {
            glyphController.connect()
        } else {
            glyphController.disconnect()
        }
    }

    val undefinedShort = stringResource(R.string.status_undefined_short)
    val undefinedFull = stringResource(R.string.status_undefined)
    val toggleVisibilityCd = stringResource(R.string.cd_toggle_visibility)
    val removeFnCd = stringResource(R.string.cd_remove_function)
    val zoomInCd = stringResource(R.string.cd_zoom_in)
    val zoomOutCd = stringResource(R.string.cd_zoom_out)
    val resetViewCd = stringResource(R.string.cd_reset_view)

    val compiledFunctions = remember(functions, angleMode) {
        functions.map { fn ->
            if (!fn.visible || fn.expression.isBlank()) {
                fn to null
            } else {
                val compiled = try {
                    Result.success(MathEngine.compile(fn.expression, angleMode))
                } catch (e: Exception) {
                    Result.failure(e)
                }
                fn to compiled
            }
        }
    }

    val matrixSize = (glyphHardwareState as? GlyphHardwareState.Connected)?.matrixSize
        ?: GlyphMatrixRenderer.DEFAULT_MATRIX_SIZE

    val glyphHalfSpan = remember(canvasSize, scale) {
        val minDim = minOf(canvasSize.width, canvasSize.height)
        if (minDim > 0 && scale > 0f) {
            (minDim / 2.0) / scale
        } else {
            4.5
        }
    }

    val glyphPixels = remember(
        glyphEnabled,
        compiledFunctions,
        activeIndex,
        centerX,
        centerY,
        glyphHalfSpan,
        glyphShowAxes,
        traceMode,
        traceX,
        matrixSize
    ) {
        if (!glyphEnabled) {
            IntArray(matrixSize * matrixSize)
        } else {
            val curves = compiledFunctions.mapIndexedNotNull { idx, (_, res) ->
                val eval = res?.getOrNull() ?: return@mapIndexedNotNull null
                GlyphFunctionCurve(evaluator = eval, isPrimary = idx == activeIndex)
            }
            val tracePt = if (traceMode) {
                val activeEval = compiledFunctions.getOrNull(activeIndex)?.second?.getOrNull()
                val ty = activeEval?.invoke(traceX) ?: Double.NaN
                if (ty.isFinite()) traceX to ty else null
            } else {
                null
            }
            GlyphMatrixRenderer.renderGraphFrame(
                curves = curves,
                centerX = centerX,
                centerY = centerY,
                halfSpan = glyphHalfSpan,
                showAxes = glyphShowAxes,
                tracePoint = tracePt,
                size = matrixSize
            )
        }
    }

    LaunchedEffect(glyphEnabled, glyphPixels, glyphBrightness, glyphHardwareState) {
        if (glyphEnabled) {
            glyphController.pushFrame(glyphPixels, glyphBrightness)
        }
    }

    val labelColorArgb = colorScheme.onSurfaceVariant.toArgb()
    val labelPaint = remember(labelColorArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = 28f
            typeface = Typeface.MONOSPACE
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallActionChip(
                    text = "+",
                    testTag = "graph_zoom_in",
                    contentDesc = zoomInCd,
                    onClick = { scale = (scale * 1.35f).coerceAtMost(4000f) }
                )
                SmallActionChip(
                    text = "−",
                    testTag = "graph_zoom_out",
                    contentDesc = zoomOutCd,
                    onClick = { scale = (scale / 1.35f).coerceAtLeast(8f) }
                )
                SmallActionChip(
                    text = stringResource(R.string.action_reset_zoom),
                    testTag = "graph_reset_zoom",
                    contentDesc = resetViewCd,
                    onClick = {
                        centerX = 0.0
                        centerY = 0.0
                        scale = 70f
                        traceX = 0.0
                    }
                )
                SmallActionChip(
                    text = stringResource(R.string.action_trace),
                    highlighted = traceMode,
                    testTag = "trace_button",
                    onClick = {
                        traceMode = !traceMode
                        if (traceMode) traceX = centerX
                    }
                )
                SmallActionChip(
                    text = stringResource(R.string.action_glyph),
                    highlighted = glyphEnabled,
                    testTag = "glyph_toggle",
                    onClick = { glyphEnabled = !glyphEnabled }
                )
                SmallActionChip(
                    text = stringResource(R.string.action_root),
                    highlighted = false,
                    testTag = "graph_newton_button",
                    onClick = {
                        val activeExpr = functions.getOrNull(activeIndex)?.expression.orEmpty()
                        onSolveEquation(activeExpr)
                    }
                )
            }

            Spacer(Modifier.width(6.dp))

            SmallActionChip(
                text = if (showKeypad) {
                    stringResource(R.string.action_hide_keypad)
                } else {
                    stringResource(R.string.action_show_keypad)
                },
                highlighted = false,
                testTag = "keypad_toggle",
                onClick = { showKeypad = !showKeypad }
            )
        }

        if (glyphEnabled) {
            GlyphMatrixPanel(
                pixels = glyphPixels,
                matrixSize = matrixSize,
                hardwareState = glyphHardwareState,
                showAxes = glyphShowAxes,
                brightnessPercent = glyphBrightness,
                onToggleAxes = { glyphShowAxes = !glyphShowAxes },
                onCycleBrightness = {
                    glyphBrightness = when (glyphBrightness) {
                        100 -> 75
                        75 -> 50
                        else -> 100
                    }
                }
            )
        }

        if (traceMode) {
            val activeFn = compiledFunctions.getOrNull(activeIndex)?.second?.getOrNull()
            val yVal = activeFn?.invoke(traceX) ?: Double.NaN
            val yText = if (yVal.isFinite()) formatNumber(yVal, undefinedFull) else undefinedShort
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surface)
                    .border(
                        1.dp,
                        colorScheme.primary.copy(alpha = 0.6f),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "x = ${formatNumber(traceX, undefinedFull)}",
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
                Text(
                    text = "y${activeIndex + 1} = $yText",
                    color = functions.getOrNull(activeIndex)?.color ?: colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colorScheme.background)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                .onSizeChanged { canvasSize = it }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("graph_canvas")
                    .pointerInput(traceMode) {
                        if (!traceMode) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val cx = centerX + (centroid.x - w / 2f) / scale
                                val cy = centerY - (centroid.y - h / 2f) / scale
                                val newScale = (scale * zoom).coerceIn(8f, 4000f)
                                centerX = cx - (centroid.x - w / 2f) / newScale - pan.x / newScale
                                centerY = cy + (centroid.y - h / 2f) / newScale + pan.y / newScale
                                scale = newScale
                            }
                        } else {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat()
                                traceX = centerX + (offset.x - w / 2f) / scale
                            }
                        }
                    }
                    .pointerInput(traceMode) {
                        if (traceMode) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val w = size.width.toFloat()
                                traceX = centerX + (change.position.x - w / 2f) / scale
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

                fun toScreenX(mx: Double): Float = ((mx - centerX) * scale + w / 2f).toFloat()
                fun toScreenY(my: Double): Float = (h / 2f - (my - centerY) * scale).toFloat()

                val minX = centerX - (w / 2.0) / scale
                val maxX = centerX + (w / 2.0) / scale
                val minY = centerY - (h / 2.0) / scale
                val maxY = centerY + (h / 2.0) / scale

                val rawStep = 110.0 / scale
                val mag = 10.0.pow(floor(log10(rawStep)))
                val norm = rawStep / mag
                val step = when {
                    norm < 1.5 -> 1.0 * mag
                    norm < 3.5 -> 2.0 * mag
                    norm < 7.5 -> 5.0 * mag
                    else -> 10.0 * mag
                }

                val startGridX = ceil(minX / step) * step
                val startGridY = ceil(minY / step) * step

                var gx = startGridX
                while (gx <= maxX) {
                    val sx = toScreenX(gx)
                    drawLine(NothingGridLine, Offset(sx, 0f), Offset(sx, h), strokeWidth = 1.5f)
                    gx += step
                }

                var gy = startGridY
                while (gy <= maxY) {
                    val sy = toScreenY(gy)
                    drawLine(NothingGridLine, Offset(0f, sy), Offset(w, sy), strokeWidth = 1.5f)
                    gy += step
                }

                gx = startGridX
                while (gx <= maxX) {
                    val sx = toScreenX(gx)
                    gy = startGridY
                    while (gy <= maxY) {
                        val sy = toScreenY(gy)
                        drawCircle(NothingGridDot, radius = 2.2f, center = Offset(sx, sy))
                        gy += step
                    }
                    gx += step
                }

                val axisX = toScreenX(0.0)
                val axisY = toScreenY(0.0)
                if (axisX in 0f..w) {
                    drawLine(NothingAxisLine, Offset(axisX, 0f), Offset(axisX, h), strokeWidth = 2.5f)
                }
                if (axisY in 0f..h) {
                    drawLine(NothingAxisLine, Offset(0f, axisY), Offset(w, axisY), strokeWidth = 2.5f)
                }

                val labelYPos = axisY.coerceIn(32f, h - 14f)
                gx = startGridX
                while (gx <= maxX) {
                    if (abs(gx) > step * 0.1) {
                        val sx = toScreenX(gx)
                        drawContext.canvas.nativeCanvas.drawText(
                            formatGridLabel(gx, step),
                            sx + 6f,
                            labelYPos - 8f,
                            labelPaint
                        )
                    }
                    gx += step
                }

                val labelXPos = axisX.coerceIn(10f, w - 80f)
                gy = startGridY
                while (gy <= maxY) {
                    if (abs(gy) > step * 0.1) {
                        val sy = toScreenY(gy)
                        drawContext.canvas.nativeCanvas.drawText(
                            formatGridLabel(gy, step),
                            labelXPos + 8f,
                            sy - 6f,
                            labelPaint
                        )
                    }
                    gy += step
                }

                val stepPx = 2f
                val jumpLimit = (maxY - minY) * 1.8

                compiledFunctions.forEach { (fn, result) ->
                    val evaluator = result?.getOrNull() ?: return@forEach
                    val path = Path()
                    var hasPrev = false
                    var prevMathY = 0.0

                    var sx = 0f
                    while (sx <= w) {
                        val mx = centerX + (sx - w / 2f) / scale
                        val my = try {
                            evaluator(mx)
                        } catch (_: Exception) {
                            Double.NaN
                        }

                        if (my.isFinite()) {
                            val sy = toScreenY(my)
                            val isDiscontinuity = hasPrev && abs(my - prevMathY) > jumpLimit
                            if (!hasPrev || isDiscontinuity) {
                                path.moveTo(sx, sy)
                            } else {
                                path.lineTo(sx, sy)
                            }
                            hasPrev = true
                            prevMathY = my
                        } else {
                            hasPrev = false
                        }
                        sx += stepPx
                    }

                    drawPath(
                        path = path,
                        color = fn.color,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                if (traceMode) {
                    val tx = toScreenX(traceX)
                    if (tx in 0f..w) {
                        drawLine(
                            color = colorScheme.onBackground.copy(alpha = 0.45f),
                            start = Offset(tx, 0f),
                            end = Offset(tx, h),
                            strokeWidth = 2f
                        )
                        val activeEval = compiledFunctions.getOrNull(activeIndex)?.second?.getOrNull()
                        val tyMath = activeEval?.invoke(traceX) ?: Double.NaN
                        if (tyMath.isFinite()) {
                            val ty = toScreenY(tyMath)
                            if (ty in -50f..(h + 50f)) {
                                val dotColor = functions.getOrNull(activeIndex)?.color ?: colorScheme.primary
                                drawCircle(colorScheme.background, radius = 12f, center = Offset(tx, ty))
                                drawCircle(dotColor, radius = 8f, center = Offset(tx, ty))
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            functions.forEachIndexed { idx, fn ->
                val isSelected = idx == activeIndex
                val hasError = compiledFunctions.getOrNull(idx)?.second?.isFailure == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("function_row_$idx")
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) colorScheme.surfaceVariant else colorScheme.surface)
                        .border(
                            width = 1.dp,
                            color = when {
                                hasError && fn.expression.isNotBlank() -> colorScheme.primary
                                isSelected -> fn.color
                                else -> colorScheme.outline
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectFunction(idx) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (fn.visible) fn.color else Color.Transparent)
                            .border(2.dp, fn.color, CircleShape)
                            .semantics { contentDescription = toggleVisibilityCd }
                            .clickable { onToggleVisible(idx) }
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "y${idx + 1} =",
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = fn.expression.ifEmpty { stringResource(R.string.hint_enter_formula) },
                        color = if (fn.expression.isEmpty()) {
                            colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        } else {
                            colorScheme.onSurface
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (functions.size > 1 || fn.expression.isNotEmpty()) {
                        Text(
                            text = "✕",
                            color = colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .semantics { contentDescription = removeFnCd }
                                .clickable { onRemoveFunction(idx) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (functions.size < 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_function_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddFunction() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_add_function),
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        if (showKeypad) {
            HorizontalDivider(color = colorScheme.outline, thickness = 1.dp)
            GraphKeypad(
                currentExpr = functions.getOrNull(activeIndex)?.expression ?: "",
                onUpdate = onUpdateActiveExpression
            )
        }
    }
}

@Composable
private fun SmallActionChip(
    text: String,
    highlighted: Boolean = false,
    testTag: String,
    contentDesc: String? = null,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .testTag(testTag)
            .let { mod ->
                if (contentDesc != null) {
                    mod.semantics { contentDescription = contentDesc }
                } else {
                    mod
                }
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) colorScheme.primary else colorScheme.surface)
            .border(
                1.dp,
                if (highlighted) colorScheme.primary else colorScheme.outline,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = colorScheme.onSurface,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GraphKeypad(
    currentExpr: String,
    onUpdate: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val rows = listOf(
        listOf("x", "^", "sin(", "cos(", "tan(", "√("),
        listOf("7", "8", "9", "(", ")", "abs("),
        listOf("4", "5", "6", "+", "−", "ln("),
        listOf("1", "2", "3", "×", "÷", "π"),
        listOf("0", ".", "e", "C", "⌫")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                row.forEach { key ->
                    val isVarX = key == "x"
                    val isClear = key == "C"
                    Box(
                        modifier = Modifier
                            .testTag("graph_key_${key.removeSuffix("(")}")
                            .weight(if (key == "⌫") 2f else 1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isVarX -> colorScheme.primary
                                    isClear -> colorScheme.surfaceVariant
                                    else -> colorScheme.surface
                                }
                            )
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable {
                                when (key) {
                                    "C" -> onUpdate("")
                                    "⌫" -> if (currentExpr.isNotEmpty()) onUpdate(currentExpr.dropLast(1))
                                    else -> onUpdate(currentExpr + key)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = key.removeSuffix("("),
                            color = if (isClear) colorScheme.primary else colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = if (isVarX) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
