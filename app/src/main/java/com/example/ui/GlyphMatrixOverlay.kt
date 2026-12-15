package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.glyph.GlyphHardwareState
import com.example.glyph.GlyphMatrixRenderer
import com.example.ui.theme.NothingBlack
import com.example.ui.theme.NothingGridDot
import com.example.ui.theme.NothingWhite

@Composable
fun GlyphMatrixPanel(
    pixels: IntArray,
    matrixSize: Int,
    hardwareState: GlyphHardwareState,
    showAxes: Boolean,
    brightnessPercent: Int,
    onToggleAxes: () -> Unit,
    onCycleBrightness: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val previewCd = stringResource(R.string.cd_glyph_preview)

    val statusText = when (hardwareState) {
        is GlyphHardwareState.Connected ->
            stringResource(R.string.glyph_status_connected, hardwareState.matrixSize)
        GlyphHardwareState.Connecting ->
            stringResource(R.string.glyph_status_connecting)
        GlyphHardwareState.SdkMissing ->
            stringResource(R.string.glyph_status_sdk_missing)
        GlyphHardwareState.UnsupportedDevice ->
            stringResource(R.string.glyph_status_unsupported)
        is GlyphHardwareState.Error ->
            stringResource(R.string.glyph_status_error, hardwareState.message)
        GlyphHardwareState.Disconnected ->
            stringResource(R.string.glyph_status_connecting)
    }

    val statusDotColor = when (hardwareState) {
        is GlyphHardwareState.Connected -> Color(0xFF32D74B)
        GlyphHardwareState.Connecting -> Color(0xFFFFB300)
        is GlyphHardwareState.Error -> colorScheme.primary
        else -> colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("glyph_matrix_panel")
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colorScheme.surface)
            .border(1.dp, colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular 25x25 physical Glyph Matrix hardware preview
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(NothingBlack)
                    .border(1.5.dp, colorScheme.outline, CircleShape)
                    .padding(6.dp)
                    .semantics { contentDescription = previewCd }
                    .testTag("glyph_matrix_canvas"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val count = matrixSize.coerceAtLeast(1)
                    val cell = minOf(size.width, size.height) / count.toFloat()
                    val offsetX = (size.width - cell * count) / 2f
                    val offsetY = (size.height - cell * count) / 2f
                    val dotRadius = cell * 0.34f
                    val brightnessFactor = brightnessPercent.coerceIn(10, 100) / 100f

                    for (row in 0 until count) {
                        for (col in 0 until count) {
                            if (!GlyphMatrixRenderer.isInsideCircleMask(col, row, count)) continue
                            val idx = row * count + col
                            val raw = pixels.getOrElse(idx) { 0 }
                            val cx = offsetX + (col + 0.5f) * cell
                            val cy = offsetY + (row + 0.5f) * cell
                            val center = Offset(cx, cy)

                            if (raw > 0) {
                                val alpha = ((raw / 255f) * brightnessFactor).coerceIn(0.14f, 1f)
                                if (raw >= 120) {
                                    drawCircle(
                                        color = NothingWhite.copy(alpha = alpha * 0.25f),
                                        radius = dotRadius * 1.7f,
                                        center = center
                                    )
                                }
                                drawCircle(
                                    color = NothingWhite.copy(alpha = alpha),
                                    radius = dotRadius,
                                    center = center
                                )
                            } else {
                                drawCircle(
                                    color = NothingGridDot.copy(alpha = 0.45f),
                                    radius = dotRadius * 0.62f,
                                    center = center
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.glyph_panel_title),
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }

                Spacer(Modifier.height(2.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlyphOptionChip(
                        label = stringResource(R.string.glyph_axes_toggle),
                        active = showAxes,
                        testTag = "glyph_axes_toggle",
                        onClick = onToggleAxes
                    )
                    GlyphOptionChip(
                        label = "$brightnessPercent%",
                        active = true,
                        testTag = "glyph_brightness_toggle",
                        onClick = onCycleBrightness
                    )
                }
            }
        }

        if (hardwareState is GlyphHardwareState.SdkMissing) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.glyph_sdk_hint),
                color = colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun GlyphOptionChip(
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) colorScheme.surfaceVariant else colorScheme.background)
            .border(
                width = 1.dp,
                color = if (active) colorScheme.primary else colorScheme.outline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}
