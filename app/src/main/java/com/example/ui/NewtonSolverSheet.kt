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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AngleMode
import com.example.FractionConverter
import com.example.NewtonResult
import com.example.NewtonSolver
import com.example.NewtonStep
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewtonSolverSheet(
    initialEquation: String,
    angleMode: AngleMode,
    ansValue: Double,
    onDismiss: () -> Unit,
    onUseRootInCalc: (String) -> Unit,
    onPlotEquation: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val undefinedLabel = stringResource(R.string.status_undefined)

    var equation by remember(initialEquation) {
        mutableStateOf(
            if (initialEquation.isNotBlank() && containsVariableX(initialEquation)) {
                initialEquation
            } else {
                "x^2 - 2"
            }
        )
    }
    var guessText by remember { mutableStateOf("1") }
    var tolerance by remember { mutableDoubleStateOf(1e-9) }
    var result by remember { mutableStateOf<NewtonResult?>(null) }
    var multiRoots by remember { mutableStateOf<List<Double>?>(null) }
    var multiRootsError by remember { mutableStateOf<String?>(null) }

    val examples = remember {
        listOf("x^2 - 2", "x^3 - x - 2", "cos(x) = x", "ln(x) + x - 3", "e^x - 3x")
    }
    val tolerances = remember {
        listOf(1e-4 to "1e-4", 1e-6 to "1e-6", 1e-9 to "1e-9", 1e-12 to "1e-12")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        contentColor = colorScheme.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colorScheme.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("newton_solver_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.newton_title),
                        color = colorScheme.onBackground,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = stringResource(R.string.newton_subtitle),
                        color = colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("newton_close_btn")
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.surface)
                        .border(1.dp, colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.newton_close),
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Quick examples row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                examples.forEach { ex ->
                    val selected = equation.trim() == ex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colorScheme.surfaceVariant else colorScheme.surface)
                            .border(
                                1.dp,
                                if (selected) colorScheme.primary else colorScheme.outline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                equation = ex
                                result = null
                                multiRoots = null
                                multiRootsError = null
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ex,
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            OutlinedTextField(
                value = equation,
                onValueChange = { equation = it },
                label = {
                    Text(
                        text = stringResource(R.string.newton_equation_label),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    color = colorScheme.onBackground
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colorScheme.primary,
                    unfocusedBorderColor = colorScheme.outline,
                    focusedLabelColor = colorScheme.primary,
                    unfocusedLabelColor = colorScheme.onSurfaceVariant,
                    cursorColor = colorScheme.primary,
                    focusedContainerColor = colorScheme.surface,
                    unfocusedContainerColor = colorScheme.surface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("newton_equation_input")
            )

            // Initial guess + tolerance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = guessText,
                    onValueChange = { guessText = it },
                    label = {
                        Text(
                            text = stringResource(R.string.newton_guess_label),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        color = colorScheme.onBackground
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = colorScheme.outline,
                        focusedLabelColor = colorScheme.primary,
                        unfocusedLabelColor = colorScheme.onSurfaceVariant,
                        cursorColor = colorScheme.primary,
                        focusedContainerColor = colorScheme.surface,
                        unfocusedContainerColor = colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("newton_guess_input")
                )

                listOf(-1.0 to "−1", 1.0 to "+1").forEach { (delta, label) ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.surfaceVariant)
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable {
                                val current = guessText.replace(",", ".").toDoubleOrNull() ?: 0.0
                                guessText = formatNumber(current + delta, "0")
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.newton_tolerance_label),
                    color = colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
                tolerances.forEach { (tol, label) ->
                    val selected = tolerance == tol
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colorScheme.primary else colorScheme.surface)
                            .border(
                                1.dp,
                                if (selected) colorScheme.primary else colorScheme.outline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { tolerance = tol }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("newton_solve_btn")
                        .clip(RoundedCornerShape(16.dp))
                        .background(colorScheme.primary)
                        .clickable {
                            multiRoots = null
                            multiRootsError = null
                            val x0 = guessText.replace(",", ".").toDoubleOrNull() ?: 1.0
                            result = NewtonSolver.solve(
                                equation = equation,
                                initialGuess = x0,
                                angleMode = angleMode,
                                ans = ansValue,
                                tolerance = tolerance
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.newton_solve_btn),
                        color = colorScheme.onPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("newton_all_roots_btn")
                        .clip(RoundedCornerShape(16.dp))
                        .background(colorScheme.surfaceVariant)
                        .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable {
                            val scan = NewtonSolver.findMultipleRoots(
                                equation = equation,
                                angleMode = angleMode,
                                ans = ansValue,
                                tolerance = tolerance
                            )
                            scan.onSuccess { roots ->
                                multiRoots = roots
                                multiRootsError = null
                                if (roots.isNotEmpty()) {
                                    guessText = formatNumber(roots.first(), "0")
                                    result = NewtonSolver.solve(
                                        equation = equation,
                                        initialGuess = roots.first(),
                                        angleMode = angleMode,
                                        ans = ansValue,
                                        tolerance = tolerance
                                    )
                                }
                            }.onFailure { err ->
                                multiRoots = null
                                multiRootsError = err.message ?: "Ошибка"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.newton_all_roots_btn),
                        color = colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("newton_plot_btn")
                        .clip(RoundedCornerShape(16.dp))
                        .background(colorScheme.surface)
                        .border(1.dp, colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .clickable {
                            val parts = equation.split("=")
                            val plotExpr = if (parts.size == 2) {
                                "(${parts[0].trim()}) - (${parts[1].trim()})"
                            } else {
                                equation.trim()
                            }
                            if (plotExpr.isNotBlank()) {
                                onPlotEquation(plotExpr)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.newton_to_graph_btn),
                        color = colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Multiple roots scan result
            if (multiRootsError != null) {
                Text(
                    text = multiRootsError ?: "",
                    color = colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            } else if (multiRoots != null) {
                val roots = multiRoots.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colorScheme.surface)
                        .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.newton_all_roots_title),
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    if (roots.isEmpty()) {
                        Text(
                            text = stringResource(R.string.newton_no_roots_found),
                            color = colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            roots.forEach { r ->
                                val rText = formatNumber(r, undefinedLabel)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colorScheme.surfaceVariant)
                                        .border(1.dp, colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            guessText = rText
                                            result = NewtonSolver.solve(
                                                equation = equation,
                                                initialGuess = r,
                                                angleMode = angleMode,
                                                ans = ansValue,
                                                tolerance = tolerance
                                            )
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "x=$rText",
                                        color = colorScheme.onSurface,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Single Newton result & step trace
            result?.let { res ->
                when (res) {
                    is NewtonResult.Converged -> {
                        val rootStr = formatNumber(res.root, undefinedLabel)
                        val frac = FractionConverter.toFraction(res.root)?.takeIf { it.isCleanFraction() }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colorScheme.surface)
                                .border(1.dp, colorScheme.primary, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.newton_root_label, res.iterations),
                                    color = colorScheme.primary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("newton_use_root_btn")
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colorScheme.surfaceVariant)
                                        .border(1.dp, colorScheme.outline, RoundedCornerShape(10.dp))
                                        .clickable { onUseRootInCalc(rootStr) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.newton_to_calc_btn),
                                        color = colorScheme.onSurface,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Text(
                                text = "x ≈ $rootStr",
                                color = colorScheme.onSurface,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                modifier = Modifier.testTag("newton_root_result")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(R.string.newton_residual_label, formatCompactNumber(res.fx)),
                                    color = colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                                if (frac != null) {
                                    Text(
                                        text = "≈ ${frac.toSimpleString()}",
                                        color = colorScheme.primary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        if (res.steps.isNotEmpty()) {
                            NewtonStepsTable(steps = res.steps)
                        }
                    }

                    is NewtonResult.Failed -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colorScheme.surface)
                                .border(1.dp, colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = res.reason,
                                color = colorScheme.primary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            res.lastX?.let { lx ->
                                Text(
                                    text = "x = ${formatCompactNumber(lx)}",
                                    color = colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (res.steps.isNotEmpty()) {
                            NewtonStepsTable(steps = res.steps)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun NewtonStepsTable(steps: List<NewtonStep>) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colorScheme.surface)
            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Text(
            text = stringResource(R.string.newton_steps_title),
            color = colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.newton_col_iter),
                color = colorScheme.primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.width(26.dp)
            )
            Text(
                text = stringResource(R.string.newton_col_x),
                color = colorScheme.primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.newton_col_fx),
                color = colorScheme.primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.newton_col_dfx),
                color = colorScheme.primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(
            color = colorScheme.outline,
            thickness = 1.dp,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 170.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(steps) { step ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${step.iteration}",
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        text = formatCompactNumber(step.x),
                        color = colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatCompactNumber(step.fx),
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatCompactNumber(step.dfx),
                        color = colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
