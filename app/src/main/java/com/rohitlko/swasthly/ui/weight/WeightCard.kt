package com.rohitlko.swasthly.ui.weight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WEIGHT_RANGE_KG
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.hasReachedTarget
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Stepper
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.profile.weightInKg
import com.rohitlko.swasthly.ui.profile.weightRangeError
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

/** The newest weigh-in, at the top of the weight page. */
@Composable
fun WeightSection(
    profile: Profile,
    onOpenReminders: () -> Unit,
    onEditProfile: () -> Unit,
    viewModel: WeightViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    var showsDialog by rememberSaveable { mutableStateOf(false) }
    WeightCard(
        state = state,
        profile = profile,
        showsDialog = showsDialog,
        onShowDialog = { showsDialog = it },
        onSave = { viewModel.save(it, profile) },
        onRemove = viewModel::removeToday,
        onOpenReminders = onOpenReminders,
        onEditProfile = onEditProfile,
    )
}

/** Asks for today's weight on top of any page: from the reminder and the + button. */
@Composable
fun WeighIn(profile: Profile, onClose: () -> Unit, viewModel: WeightViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refreshDay() }
    // Waits for the earlier weights, so the dialog starts from the right number.
    if (state.isLoading) return
    if (state.entries == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    TodayWeightDialog(state, profile, { viewModel.save(it, profile) }, viewModel::removeToday, onClose)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeightCard(
    state: WeightState,
    profile: Profile,
    showsDialog: Boolean,
    onShowDialog: (Boolean) -> Unit,
    onSave: (weightKg: Double) -> Unit,
    onRemove: () -> Unit,
    onOpenReminders: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val units = profile.units
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CardTitle(R.string.weight_title)
            if (state.entries == null) {
                if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else FormError(R.string.weight_error_load)
                return@Column
            }
            val latest = state.latest
            if (latest == null) {
                Text(stringResource(R.string.weight_empty), textAlign = TextAlign.Center)
            } else {
                Text(
                    text = weightText(showWeight(latest.weightKg, units), units),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!state.isDoneToday) Text(stringResource(R.string.weight_last, dayText(latest.day)))
                state.entries.getOrNull(1)?.let { Text(changeText(latest, it, units)) }
                if (profile.hasReachedTarget(latest.weightKg)) {
                    Text(stringResource(R.string.weight_target_reached), textAlign = TextAlign.Center)
                    TextButton(onEditProfile) { Text(stringResource(R.string.home_edit_profile)) }
                }
            }
            FormError(state.error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                FilledTonalButton({ onShowDialog(true) }) {
                    Text(stringResource(if (state.isDoneToday) R.string.weight_change else R.string.weight_add))
                }
                TextButton(onOpenReminders) { Text(stringResource(R.string.weight_reminder)) }
            }
        }
    }
    if (showsDialog) TodayWeightDialog(state, profile, onSave, onRemove) { onShowDialog(false) }
}

@Composable
private fun TodayWeightDialog(
    state: WeightState,
    profile: Profile,
    onSave: (Double) -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
) = WeightDialog(
    title = stringResource(R.string.weight_dialog_title),
    startKg = state.latest?.weightKg ?: profile.weightKg,
    units = profile.units,
    onSave = onSave,
    onRemove = onRemove.takeIf { state.isDoneToday },
    onClose = onClose,
)

@Composable
internal fun WeightDialog(
    title: String,
    startKg: Double,
    units: Units,
    onSave: (Double) -> Unit,
    onRemove: (() -> Unit)?,
    onClose: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(showWeight(startKg, units)) }
    var showsError by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Stepper(stringResource(unitName(units)), text, step = 0.1, lowest = 0.0) {
                    text = it
                    showsError = false
                }
                if (showsError) FormError(weightRangeError(units))
                Text(stringResource(R.string.weight_note), style = MaterialTheme.typography.bodySmall)
                if (onRemove != null) {
                    TextButton(
                        onClick = {
                            onRemove()
                            onClose()
                        },
                    ) { Text(stringResource(R.string.weight_remove)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val kg = weightInKg(text, units)
                    if (kg != null && kg in WEIGHT_RANGE_KG) {
                        onSave(kg)
                        onClose()
                    } else {
                        showsError = true
                    }
                },
            ) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Compares the numbers as shown, so the difference always adds up on screen. */
@Composable
private fun changeText(latest: WeightEntry, earlier: WeightEntry, units: Units): String {
    fun shown(entry: WeightEntry) = parseNumber(showWeight(entry.weightKg, units)) ?: 0.0
    val amount = formatNumber((shown(latest) - shown(earlier)).absoluteValue)
    val day = dayText(earlier.day)
    return when {
        amount == "0" -> stringResource(R.string.weight_same, day)
        latest.weightKg < earlier.weightKg -> stringResource(R.string.weight_less, weightText(amount, units), day)
        else -> stringResource(R.string.weight_more, weightText(amount, units), day)
    }
}

@Composable
internal fun weightText(number: String, units: Units) = "$number ${stringResource(unitName(units))}"

private fun unitName(units: Units) = if (units == Units.Metric) R.string.unit_kg else R.string.unit_lb

@Composable
internal fun dayText(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("EEE, d MMM", LocalConfiguration.current.locales[0]))
