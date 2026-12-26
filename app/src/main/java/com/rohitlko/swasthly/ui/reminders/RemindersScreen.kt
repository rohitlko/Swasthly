package com.rohitlko.swasthly.ui.reminders

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.domain.WATER_HOURS
import com.rohitlko.swasthly.domain.waterTimes
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val MEALS = listOf(ReminderKind.Breakfast, ReminderKind.Lunch, ReminderKind.Dinner, ReminderKind.Snack)

@Composable
fun RemindersScreen(onBack: () -> Unit, viewModel: RemindersViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(context.canNotify()) }
    // The user may come back from the phone's settings.
    LifecycleResumeEffect(Unit) {
        canNotify = context.canNotify()
        onPauseOrDispose { }
    }
    val ask = rememberNotificationRequest { canNotify = context.canNotify() }
    RemindersContent(
        settings = settings,
        canNotify = canNotify,
        onChange = { new ->
            if ((new.on - settings.on).isNotEmpty()) ask()
            viewModel.change(new)
        },
        onOpenSettings = context::openNotificationSettings,
        onBack = onBack,
    )
}

@Composable
fun RemindersContent(
    settings: ReminderSettings,
    canNotify: Boolean,
    onChange: (ReminderSettings) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val toggle = { kind: ReminderKind, isOn: Boolean ->
        onChange(settings.copy(on = if (isOn) settings.on + kind else settings.on - kind))
    }
    val setTime = { kind: ReminderKind, time: LocalTime -> onChange(settings.copy(times = settings.times + (kind to time))) }

    @Composable
    fun Single(kind: ReminderKind, @StringRes title: Int, @StringRes note: Int) = AppCard {
        Column(Modifier.padding(16.dp)) {
            ReminderRow(stringResource(title), kind in settings.on, { toggle(kind, it) }, settings.timeOf(kind)) {
                setTime(kind, it)
            }
            Note(stringResource(note))
        }
    }

    AppPage(stringResource(R.string.reminders_title), onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!canNotify && settings.on.isNotEmpty()) {
                AppCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.reminders_blocked))
                        Button(onOpenSettings) { Text(stringResource(R.string.reminders_open_settings)) }
                    }
                }
            }
            Single(ReminderKind.Weight, R.string.reminder_weight, R.string.reminder_weight_note)
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    MEALS.forEach { kind ->
                        ReminderRow(
                            stringResource(kind.mealName()), kind in settings.on, { toggle(kind, it) },
                            settings.timeOf(kind),
                        ) { setTime(kind, it) }
                    }
                    Note(stringResource(R.string.reminder_meals_note))
                }
            }
            WaterReminder(settings, onChange, { toggle(ReminderKind.Water, it) }, { setTime(ReminderKind.Water, it) })
            Single(ReminderKind.Workout, R.string.reminder_workout, R.string.reminder_workout_note)
            Single(ReminderKind.Habits, R.string.reminder_habits, R.string.reminder_habits_note)
            Note(stringResource(R.string.reminders_note))
        }
    }
}

@Composable
private fun WaterReminder(
    settings: ReminderSettings,
    onChange: (ReminderSettings) -> Unit,
    onToggle: (Boolean) -> Unit,
    onStartChange: (LocalTime) -> Unit,
) = AppCard {
    Column(Modifier.padding(16.dp)) {
        val isOn = ReminderKind.Water in settings.on
        ReminderRow(stringResource(R.string.reminder_water), isOn, onToggle)
        if (isOn) {
            TimeRow(R.string.reminder_water_from, settings.timeOf(ReminderKind.Water), onStartChange)
            TimeRow(R.string.reminder_water_until, settings.waterUntil) { onChange(settings.copy(waterUntil = it)) }
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                WATER_HOURS.forEachIndexed { index, hours ->
                    SegmentedButton(
                        selected = hours == settings.waterEveryHours,
                        onClick = { onChange(settings.copy(waterEveryHours = hours)) },
                        shape = SegmentedButtonDefaults.itemShape(index, WATER_HOURS.size),
                    ) { Text(pluralStringResource(R.plurals.reminder_every_hours, hours, hours)) }
                }
            }
            val times = settings.waterTimes().map { timeText(it) }
            Note(stringResource(R.string.reminder_water_times, times.joinToString()))
        }
        Note(stringResource(R.string.reminder_water_note))
    }
}

/** Without a [time], only the switch is shown. */
@Composable
private fun ReminderRow(
    name: String,
    isOn: Boolean,
    onToggle: (Boolean) -> Unit,
    time: LocalTime? = null,
    onTimeChange: (LocalTime) -> Unit = {},
) = Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
    )
    if (time != null) TimeButton(name, time, onTimeChange)
    Switch(isOn, onToggle, Modifier.semantics { contentDescription = name })
}

@Composable
private fun TimeRow(@StringRes label: Int, time: LocalTime, onChange: (LocalTime) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        TimeButton(stringResource(label), time, onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(name: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var showsPicker by remember { mutableStateOf(false) }
    val shown = timeText(time)
    val description = stringResource(R.string.reminder_change_time, name, shown)
    TextButton({ showsPicker = true }, Modifier.semantics { contentDescription = description }) {
        Text(shown, style = MaterialTheme.typography.titleMedium)
    }
    if (!showsPicker) return
    val picker = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = { showsPicker = false },
        title = { Text(name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TimePicker(
                    picker,
                    colors = TimePickerDefaults.colors(
                        periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        periodSelectorSelectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onChange(LocalTime.of(picker.hour, picker.minute))
                    showsPicker = false
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton({ showsPicker = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Note(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Follows the phone's 12 or 24 hour setting. */
@Composable
private fun timeText(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm\u00A0a"
    return time.format(DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0]))
}

@StringRes
private fun ReminderKind.mealName(): Int = when (this) {
    ReminderKind.Breakfast -> R.string.meal_breakfast
    ReminderKind.Lunch -> R.string.meal_lunch
    ReminderKind.Dinner -> R.string.meal_dinner
    else -> R.string.meal_snack
}
