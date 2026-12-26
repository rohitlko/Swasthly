package com.rohitlko.swasthly.ui.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.MAX_HABIT_NAME_LENGTH
import com.rohitlko.swasthly.ui.auth.FormError
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HabitsScreen(onBack: () -> Unit, viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    HabitsContent(
        state = state,
        onSetDone = viewModel::setDone,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = onBack,
    )
}

private sealed interface HabitDialog {
    data object Add : HabitDialog
    data class Edit(val habit: HabitItem) : HabitDialog
    data class Delete(val habit: HabitItem) : HabitDialog
}

@Composable
fun HabitsContent(
    state: HabitsState,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onSave: (habitId: String?, name: String, weekdays: Set<DayOfWeek>) -> Unit,
    onDelete: (habitId: String) -> Unit,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<HabitDialog?>(null) }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.habits_title), style = MaterialTheme.typography.headlineMedium)
                FormError(state.error)
                val habits = state.habits
                if (habits == null) {
                    HabitsNotShown(state.isLoading)
                } else {
                    if (habits.isEmpty()) Text(stringResource(R.string.habits_empty))
                    habits.forEach { habit ->
                        HabitCard(
                            habit = habit,
                            today = state.today,
                            onSetDone = onSetDone,
                            onEdit = { dialog = HabitDialog.Edit(habit) },
                            onDelete = { dialog = HabitDialog.Delete(habit) },
                        )
                    }
                    Button(
                        onClick = { dialog = HabitDialog.Add },
                        enabled = state.canAdd,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.habits_add))
                    }
                    if (!state.canAdd) Text(stringResource(R.string.habits_limit, MAX_HABITS))
                }
                TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.profile_back))
                }
            }
        }
    }

    val close = { dialog = null }
    when (val open = dialog) {
        HabitDialog.Add -> HabitFormDialog(null, onSave = { name, days -> onSave(null, name, days) }, close)
        is HabitDialog.Edit ->
            HabitFormDialog(open.habit, onSave = { name, days -> onSave(open.habit.id, name, days) }, close)
        is HabitDialog.Delete -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.habits_delete_title)) },
            text = { Text(stringResource(R.string.habits_delete_text, open.habit.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(open.habit.id)
                        close()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.habits_delete_button),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
        )
        null -> Unit
    }
}

@Composable
private fun HabitCard(
    habit: HabitItem,
    today: LocalDate,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text(habit.name, style = MaterialTheme.typography.titleMedium)
            Text(daysText(habit.weekdays), style = MaterialTheme.typography.bodyMedium)
            Text(streakText(habit.streaks), style = MaterialTheme.typography.bodyMedium)
            if (habit.isPlannedToday) {
                TickRow(stringResource(R.string.habits_today), null, habit.isDoneToday) {
                    onSetDone(habit.id, today, it)
                }
            }
            if (habit.isPlannedYesterday) {
                TickRow(stringResource(R.string.habits_yesterday), null, habit.isDoneYesterday) {
                    onSetDone(habit.id, today.minusDays(1), it)
                }
            }
            Row {
                TextButton(onClick = onEdit) { Text(stringResource(R.string.habits_edit_button)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.habits_delete_button)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitFormDialog(
    habit: HabitItem?,
    onSave: (name: String, weekdays: Set<DayOfWeek>) -> Unit,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(habit?.name.orEmpty()) }
    var weekdays by remember { mutableStateOf(habit?.weekdays ?: DayOfWeek.entries.toSet()) }
    var showsErrors by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(stringResource(if (habit == null) R.string.habits_add else R.string.habits_edit))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_HABIT_NAME_LENGTH) },
                    label = { Text(stringResource(R.string.habits_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showsErrors && name.isBlank()) FormError(R.string.habits_error_name)
                if (habit == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stringArrayResource(R.array.habits_suggestions).forEach { suggestion ->
                            SuggestionChip(onClick = { name = suggestion }, label = { Text(suggestion) })
                        }
                    }
                }
                Text(stringResource(R.string.habits_days), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isEveryDay = weekdays.size == DayOfWeek.entries.size
                    FilterChip(
                        selected = isEveryDay,
                        onClick = { weekdays = if (isEveryDay) emptySet() else DayOfWeek.entries.toSet() },
                        label = { Text(stringResource(R.string.habits_every_day)) },
                    )
                    weekInOrder().forEach { day ->
                        FilterChip(
                            selected = day in weekdays,
                            onClick = { weekdays = if (day in weekdays) weekdays - day else weekdays + day },
                            label = { Text(day.shortName()) },
                        )
                    }
                }
                if (showsErrors && weekdays.isEmpty()) FormError(R.string.habits_error_days)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank() || weekdays.isEmpty()) {
                        showsErrors = true
                    } else {
                        onSave(name, weekdays)
                        onClose()
                    }
                },
            ) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun daysText(weekdays: Set<DayOfWeek>): String =
    if (weekdays.size == DayOfWeek.entries.size) {
        stringResource(R.string.habits_every_day)
    } else {
        weekInOrder().filter { it in weekdays }.joinToString { it.shortName() }
    }

/** Starts on Sunday or Monday, depending on the phone's region. */
private fun weekInOrder(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return List(DayOfWeek.entries.size) { first.plus(it.toLong()) }
}

private fun DayOfWeek.shortName(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())
