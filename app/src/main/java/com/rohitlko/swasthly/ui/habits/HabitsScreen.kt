package com.rohitlko.swasthly.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.MAX_HABIT_NAME_LENGTH
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CalendarButton
import com.rohitlko.swasthly.ui.components.DayHeader
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.MonthCalendar
import com.rohitlko.swasthly.ui.components.Tag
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
        onChoose = viewModel::choose,
        onMoveMonth = viewModel::moveMonth,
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
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onSave: (habitId: String?, name: String, weekdays: Set<DayOfWeek>) -> Unit,
    onDelete: (habitId: String) -> Unit,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<HabitDialog?>(null) }

    var isCalendarOpen by rememberSaveable { mutableStateOf(false) }

    AppPage(
        title = stringResource(R.string.habits_title),
        onBack = onBack,
        actions = {
            if (!state.habits.isNullOrEmpty()) CalendarButton(isCalendarOpen) { isCalendarOpen = it }
        },
    ) { innerPadding ->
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
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FormError(state.error)
                val habits = state.habits
                if (habits == null) {
                    HabitsNotShown(state.isLoading)
                } else {
                    if (habits.isEmpty()) EmptyNote(R.drawable.ic_habit, stringResource(R.string.habits_empty))
                    if (habits.isNotEmpty()) {
                        MonthCalendar(
                            isOpen = isCalendarOpen,
                            shown = state.shown,
                            progressOf = { day -> state.shares[day]?.let { it.done / it.planned.toFloat() } },
                            describe = { day ->
                                state.shares[day]?.let { stringResource(R.string.habits_day_share, it.done, it.planned) }
                                    ?: stringResource(R.string.habits_day_free)
                            },
                            onChoose = onChoose,
                            onMoveMonth = onMoveMonth,
                        )
                        StreakCard(state.streaks)
                        DayHeader(state.shown, onChoose)
                    }
                    habits.forEach { habit ->
                        HabitCard(
                            habit = habit,
                            shown = state.shown,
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

/** The streak of all habits together. */
@Composable
private fun StreakCard(streaks: HabitStreaks) = AppCard(isHighlighted = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(R.string.habits_current_streak to streaks.current, R.string.habits_best_streak to streaks.best)
                .forEach { (label, days) ->
                    // Read as one: "Current streak, 4 days".
                    Column(
                        Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                    ) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                        Text(
                            pluralStringResource(R.plurals.habits_days, days, days),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
        }
        Text(stringResource(R.string.habits_streak_note), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HabitCard(
    habit: HabitItem,
    shown: ShownDay,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    AppCard {
        Column(Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 4.dp)) {
            if (habit.isPlanned) {
                TickRow(habit.name, daysText(habit.weekdays), habit.isDone) { onSetDone(habit.id, shown.day, it) }
            } else {
                Column(Modifier.padding(vertical = 10.dp)) {
                    Text(habit.name)
                    Text(
                        stringResource(R.string.habits_not_planned, daysText(habit.weekdays)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Tag(streakText(habit.streaks), isAccent = habit.streaks.current > 0)
            if (habit.week.isNotEmpty()) LastWeek(habit.week, shown.today)
            Row {
                TextButton(onClick = onEdit) { Text(stringResource(R.string.habits_edit_button)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.habits_delete_button)) }
            }
        }
    }
}

/** Seven circles ending today. The shapes differ too, so it doesn't depend on colour alone. */
@Composable
private fun LastWeek(week: List<HabitDay>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val summary = pluralStringResource(R.plurals.habits_last_week, week.count { it == HabitDay.Done }, week.count { it == HabitDay.Done })
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp)
            .clearAndSetSemantics { contentDescription = summary },
    ) {
        week.forEachIndexed { index, status ->
            val day = today.minusDays((week.lastIndex - index).toLong())
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, LocalConfiguration.current.locales[0]),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                val circle = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                Box(
                    modifier = when (status) {
                        HabitDay.Done -> circle.background(colors.primary)
                        HabitDay.Missed -> circle.border(1.5.dp, colors.outlineVariant, CircleShape)
                        HabitDay.Open -> circle.border(2.dp, colors.primary, CircleShape)
                        HabitDay.NotPlanned -> circle
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    when (status) {
                        HabitDay.Done ->
                            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), colors.onPrimary)
                        HabitDay.NotPlanned -> Box(Modifier.size(5.dp).background(colors.outlineVariant, CircleShape))
                        else -> Unit
                    }
                }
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
