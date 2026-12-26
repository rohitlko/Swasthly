package com.rohitlko.swasthly.ui.water

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.water.MAX_WATER_PER_DAY_ML
import com.rohitlko.swasthly.domain.DRINK_RANGE_ML
import com.rohitlko.swasthly.domain.WATER_GOAL_RANGE_ML
import com.rohitlko.swasthly.domain.mlToShown
import com.rohitlko.swasthly.domain.shownToMl
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.OpeningCardTitle
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.profile.parseNumber

@Composable
fun WaterSection(profile: Profile, onOpen: () -> Unit, viewModel: WaterViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    WaterCard(
        state = state,
        suggestedGoalMl = suggestedWaterGoalMl(profile.weightKg),
        units = profile.units,
        onAdd = viewModel::add,
        onUndo = viewModel::undo,
        onGoalChange = viewModel::setGoal,
        onOpen = onOpen,
    )
}

private enum class WaterDialog { Drink, Goal, Total }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterCard(
    state: WaterState,
    suggestedGoalMl: Int,
    units: Units,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onGoalChange: (Int?) -> Unit,
    /** On Today, the card opens the water page. */
    onOpen: (() -> Unit)? = null,
    /** On the water page, a day's total can be corrected. */
    onTotalChange: ((Int) -> Unit)? = null,
    /** The days below the glass on the water page. */
    week: @Composable () -> Unit = {},
) {
    var dialog by remember { mutableStateOf<WaterDialog?>(null) }
    val isMetric = units == Units.Metric
    val goalMl = state.customGoalMl ?: suggestedGoalMl
    val total = state.totalMl
    // Today keeps a simple bar.
    val isPage = onOpen == null

    AppCard(onClick = onOpen) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onOpen != null) OpeningCardTitle(R.string.water_title)
            if (total == null && !(isPage && state.isLoading)) {
                if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else FormError(R.string.water_error_load)
                return@Column
            }
            // The page keeps the water of the day before while another day loads, so nothing jumps.
            val known = remember { intArrayOf(0) }
            if (total != null) known[0] = total
            val shownMl = known[0]
            val isReached = shownMl >= goalMl
            val description = @Composable { shown: Int ->
                stringResource(
                    if (isMetric) R.string.water_progress_ml else R.string.water_progress_oz, shown, mlToShown(goalMl, units),
                )
            }
            if (isPage) {
                WaterGlass(shownMl, goalMl, units, isLoading = total == null, description(mlToShown(shownMl, units)))
            } else {
                Text(
                    text = description(countingTo(mlToShown(shownMl, units))),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                val progress by animateFloatAsState((shownMl / goalMl.toFloat()).coerceIn(0f, 1f), label = "water")
                LinearProgressIndicator(
                    progress = { progress },
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                )
            }
            AnimatedVisibility(isReached) {
                val text = if (state.shown.isToday) R.string.water_reached else R.string.water_reached_day
                Tag(stringResource(text), isAccent = true)
            }
            val haptics = LocalHapticFeedback.current
            // Only when a drink reaches the goal, not when the card or another day opens.
            var wasReached by remember(state.shown.day) { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(state.shown.day, total == null, isReached) {
                if (total == null) return@LaunchedEffect
                if (isReached && wasReached == false) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                wasReached = isReached
            }
            week()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                // A glass and a bottle.
                (if (isMetric) listOf(250, 500) else listOf(8, 16)).forEach { amount ->
                    val text = stringResource(if (isMetric) R.string.water_add_ml else R.string.water_add_oz, amount)
                    val add = { onAdd(shownToMl(amount.toDouble(), units)) }
                    when {
                        !isPage -> FilledTonalButton(add) { Text(text) }
                        amount == 250 || amount == 8 -> DrinkButton(text, R.drawable.ic_glass, add)
                        else -> DrinkButton(text, R.drawable.ic_bottle, add)
                    }
                }
                TextButton(onClick = { dialog = WaterDialog.Drink }) {
                    Text(stringResource(R.string.water_other))
                }
            }
            FormError(state.error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                TextButton(onClick = onUndo, enabled = state.canUndo) {
                    Text(stringResource(R.string.water_undo))
                }
                if (onTotalChange != null) {
                    TextButton(onClick = { dialog = WaterDialog.Total }) {
                        Text(stringResource(R.string.water_correct))
                    }
                }
                TextButton(onClick = { dialog = WaterDialog.Goal }) {
                    Text(stringResource(R.string.water_change_goal))
                }
            }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        WaterDialog.Drink -> AmountDialog(
            title = R.string.water_add_title,
            confirm = R.string.water_add_button,
            initialMl = null,
            rangeMl = DRINK_RANGE_ML,
            units = units,
            onConfirm = onAdd,
            onClose = close,
        )
        WaterDialog.Goal -> AmountDialog(
            title = R.string.water_goal_title,
            confirm = R.string.profile_save,
            initialMl = goalMl,
            rangeMl = WATER_GOAL_RANGE_ML,
            units = units,
            onConfirm = onGoalChange,
            onClose = close,
        ) {
            Text(stringResource(R.string.water_goal_note), style = MaterialTheme.typography.bodySmall)
            TextButton(
                onClick = {
                    onGoalChange(null)
                    close()
                },
            ) {
                Text(stringResource(R.string.water_goal_suggested, amountText(suggestedGoalMl, units)))
            }
        }
        WaterDialog.Total -> AmountDialog(
            title = R.string.water_correct_title,
            confirm = R.string.profile_save,
            initialMl = total,
            rangeMl = 0..MAX_WATER_PER_DAY_ML,
            units = units,
            onConfirm = { onTotalChange?.invoke(it) },
            onClose = close,
        )
        null -> Unit
    }
}

@Composable
private fun AmountDialog(
    @StringRes title: Int,
    @StringRes confirm: Int,
    initialMl: Int?,
    rangeMl: IntRange,
    units: Units,
    onConfirm: (Int) -> Unit,
    onClose: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    var text by remember { mutableStateOf(initialMl?.let { mlToShown(it, units).toString() }.orEmpty()) }
    var showsError by remember { mutableStateOf(false) }
    val submit = {
        val ml = parseNumber(text)?.let { shownToMl(it, units) }
        if (ml != null && ml in rangeMl) {
            onConfirm(ml)
            onClose()
        } else {
            showsError = true
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it.take(6)
                        showsError = false
                    },
                    label = {
                        Text(
                            stringResource(
                                if (units == Units.Metric) R.string.water_label_ml else R.string.water_label_oz,
                            ),
                        )
                    },
                    isError = showsError,
                    supportingText = if (showsError) {
                        {
                            Text(
                                stringResource(
                                    R.string.water_error_range,
                                    amountText(rangeMl.first, units, atLeast = rangeMl.first.coerceAtMost(1)),
                                    amountText(rangeMl.last, units),
                                ),
                            )
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                extra()
            }
        },
        confirmButton = { TextButton(onClick = submit) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun amountText(ml: Int, units: Units, atLeast: Int = 0): String = stringResource(
    if (units == Units.Metric) R.string.water_amount_ml else R.string.water_amount_oz,
    mlToShown(ml, units).coerceAtLeast(atLeast),
)
