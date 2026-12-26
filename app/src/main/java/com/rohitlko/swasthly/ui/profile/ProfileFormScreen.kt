package com.rohitlko.swasthly.ui.profile

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.CardShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Used both for the first setup and for editing later.
 * [exitText] is the button that leaves the form: log out during setup, cancel while editing.
 */
@Composable
fun ProfileFormScreen(
    userId: String,
    viewModel: ProfileFormViewModel,
    @StringRes exitText: Int,
    onExit: () -> Unit,
    onSaved: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
) {
    val state = viewModel.state

    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    BackHandler(enabled = state.page != ProfilePage.AboutYou) { viewModel.back() }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // A new page starts scrolled to the top.
            key(state.page) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val step = state.page.ordinal + 1
                    val steps = ProfilePage.entries.size
                    LinearProgressIndicator(
                        progress = { step / steps.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.profile_step, step, steps),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    when (state.page) {
                        ProfilePage.AboutYou -> AboutYouPage(state, viewModel)
                        ProfilePage.Body -> BodyPage(state, viewModel)
                        ProfilePage.Goal -> GoalPage(state, viewModel)
                    }
                    FormError(state.saveError)
                    SubmitButton(
                        text = if (step == steps) R.string.profile_save else R.string.profile_next,
                        isLoading = state.isSaving,
                        onClick = { viewModel.next(userId) },
                    )
                    TextButton(
                        onClick = { if (!viewModel.back()) onExit() },
                        enabled = !state.isSaving,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(stringResource(if (step == 1) exitText else R.string.profile_back))
                    }
                    if (onDelete != null && step == 1) {
                        TextButton(onDelete, Modifier.align(Alignment.CenterHorizontally), enabled = !state.isSaving) {
                            Text(stringResource(R.string.delete_title))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutYouPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_about_title)
    Text(stringResource(R.string.profile_about_explanation))
    OutlinedTextField(
        value = state.firstName,
        onValueChange = viewModel::onFirstNameChange,
        label = { Text(stringResource(R.string.profile_first_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    BirthDateField(state.birthDate, viewModel::onBirthDateChange)
    FormError(state.errors[ProfileField.BirthDate])

    Label(R.string.profile_sex)
    Chips(
        options = Sex.entries,
        selected = state.sex,
        onSelect = viewModel::onSexChange,
        text = {
            stringResource(if (it == Sex.Female) R.string.profile_female else R.string.profile_male)
        },
    )
    Text(stringResource(R.string.profile_sex_explanation), style = MaterialTheme.typography.bodySmall)
    FormError(state.errors[ProfileField.Sex])
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(value: LocalDate?, onChange: (LocalDate) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }

    OutlinedButton(onClick = { isOpen = true }, modifier = Modifier.fillMaxWidth()) {
        Text(
            if (value == null) {
                stringResource(R.string.profile_birth_date)
            } else {
                stringResource(
                    R.string.profile_birth_date_value,
                    value.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                )
            },
        )
    }

    if (isOpen) {
        // The date picker works in UTC, so convert with UTC or the day can shift by one.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = value?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = 1900..LocalDate.now().year,
            initialDisplayMode = DisplayMode.Input, // Typing beats scrolling back 30 years.
        )
        DatePickerDialog(
            onDismissRequest = { isOpen = false },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedDateMillis != null,
                    onClick = {
                        picker.selectedDateMillis?.let {
                            onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        isOpen = false
                    },
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = picker)
        }
    }
}

@Composable
private fun BodyPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_body_title)
    Chips(
        options = Units.entries,
        selected = state.units,
        onSelect = viewModel::onUnitsChange,
        text = {
            stringResource(if (it == Units.Metric) R.string.profile_metric else R.string.profile_imperial)
        },
    )
    if (state.units == Units.Metric) {
        NumberField(state.heightCm, viewModel::onHeightCmChange, R.string.profile_height_cm)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(
                state.heightFeet,
                viewModel::onHeightFeetChange,
                R.string.profile_height_ft,
                Modifier.weight(1f),
            )
            NumberField(
                state.heightInches,
                viewModel::onHeightInchesChange,
                R.string.profile_height_in,
                Modifier.weight(1f),
            )
        }
    }
    FormError(state.errors[ProfileField.Height])
    NumberField(
        state.weight,
        viewModel::onWeightChange,
        if (state.units == Units.Metric) R.string.profile_weight_kg else R.string.profile_weight_lb,
    )
    FormError(state.errors[ProfileField.Weight])
}

@Composable
private fun GoalPage(state: ProfileFormState, viewModel: ProfileFormViewModel) {
    Title(R.string.profile_goal_title)
    Label(R.string.profile_activity)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        ActivityLevel.entries.forEach { level ->
            val (name, description) = level.texts()
            ChoiceRow(name, description, state.activityLevel == level) {
                viewModel.onActivityLevelChange(level)
            }
        }
    }
    FormError(state.errors[ProfileField.Activity])

    Label(R.string.profile_goal)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        Goal.entries.forEach { goal ->
            ChoiceRow(goal.text(), null, state.goal == goal) { viewModel.onGoalChange(goal) }
        }
    }
    FormError(state.errors[ProfileField.Goal])

    if (state.paceOptionsKg.isEmpty()) return
    val isMetric = state.units == Units.Metric
    NumberField(
        state.targetWeight,
        viewModel::onTargetWeightChange,
        if (isMetric) R.string.profile_target_kg else R.string.profile_target_lb,
    )
    FormError(state.errors[ProfileField.TargetWeight])
    Label(R.string.profile_pace)
    Chips(
        options = state.paceOptionsKg,
        selected = state.weeklyPaceKg,
        onSelect = viewModel::onWeeklyPaceChange,
        // 0.25 kg is close to half a pound, so pounds are shown as 0.5, 1 and 1.5.
        text = {
            if (isMetric) {
                stringResource(R.string.profile_pace_kg, it.toString())
            } else {
                stringResource(R.string.profile_pace_lb, formatNumber(it * 2))
            }
        },
    )
}

@Composable
private fun Title(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.headlineSmall)

@Composable
private fun Label(@StringRes text: Int) =
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(6)) },
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun <T> Chips(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    text: @Composable (T) -> String,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(text(option)) },
            )
        }
    }
}

@Composable
private fun ChoiceRow(
    @StringRes name: Int,
    @StringRes description: Int?,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(if (isSelected) colors.primaryContainer else colors.surfaceContainer)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Column {
            Text(stringResource(name))
            if (description != null) {
                Text(stringResource(description), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun ActivityLevel.texts(): Pair<Int, Int> = when (this) {
    ActivityLevel.Sitting -> R.string.activity_sitting to R.string.activity_sitting_text
    ActivityLevel.Light -> R.string.activity_light to R.string.activity_light_text
    ActivityLevel.Active -> R.string.activity_active to R.string.activity_active_text
    ActivityLevel.VeryActive -> R.string.activity_very_active to R.string.activity_very_active_text
}

@StringRes
internal fun Goal.text(): Int = when (this) {
    Goal.Lose -> R.string.goal_lose
    Goal.Maintain -> R.string.goal_maintain
    Goal.Gain -> R.string.goal_gain
}
