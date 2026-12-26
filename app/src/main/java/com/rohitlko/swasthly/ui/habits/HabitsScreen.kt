package com.rohitlko.swasthly.ui.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.isCompletedBy
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CalendarButton
import com.rohitlko.swasthly.ui.components.Confetti
import com.rohitlko.swasthly.ui.components.DayBar
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.MonthCalendar
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HabitsScreen(
    onOpenForm: (habitId: String?) -> Unit,
    onOpenStats: (habitId: String) -> Unit,
    onBack: () -> Unit,
    viewModel: HabitsViewModel = hiltViewModel(),
) {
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
        onSetAmount = viewModel::setAmount,
        onOpenForm = onOpenForm,
        onOpenStats = onOpenStats,
        onDelete = viewModel::delete,
        onBack = onBack,
    )
}

@Composable
fun HabitsContent(
    state: HabitsState,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onSetAmount: (habitId: String, day: LocalDate, amount: Int) -> Unit,
    /** Null adds a new habit. */
    onOpenForm: (habitId: String?) -> Unit,
    onOpenStats: (habitId: String) -> Unit,
    onDelete: (habitId: String) -> Unit,
    onBack: () -> Unit,
) {
    var deleting by remember { mutableStateOf<HabitItem?>(null) }
    var isCalendarOpen by rememberSaveable { mutableStateOf(false) }
    var completedDays by remember { mutableIntStateOf(0) }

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
            val habits = state.habits
            Column(Modifier.widthIn(max = 480.dp)) {
                // Always on screen, so it's clear which day is being changed.
                if (!habits.isNullOrEmpty()) DayBar(state.shown, onChoose, Modifier.padding(horizontal = 16.dp))
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FormError(state.error)
                    if (habits == null) {
                        HabitsNotShown(state.isLoading)
                        return@Column
                    }
                    if (habits.isEmpty()) {
                        EmptyNote(R.drawable.ic_habit, stringResource(R.string.habits_empty))
                    } else {
                        MonthCalendar(
                            isOpen = isCalendarOpen,
                            shown = state.shown,
                            progressOf = { day -> state.shareOf(day)?.let { it.done / it.planned.toFloat() } },
                            describe = { day ->
                                state.shareOf(day)?.let { stringResource(R.string.habits_day_share, it.done, it.planned) }
                                    ?: stringResource(R.string.habits_day_free)
                            },
                            onChoose = onChoose,
                            onMoveMonth = onMoveMonth,
                            slides = true,
                        )
                        StreakCard(state.streaks)
                    }
                    val today = state.shown.today
                    fun celebrate(habitId: String, day: LocalDate) {
                        if (habits.map { it.habit }.isCompletedBy(habitId, day, today)) completedDays++
                    }
                    habits.forEach { habit ->
                        key(habit.id) {
                            HabitCard(
                                habit = habit,
                                shown = state.shown,
                                onSetDone = { day, isDone ->
                                    if (isDone) celebrate(habit.id, day)
                                    onSetDone(habit.id, day, isDone)
                                },
                                onSetAmount = { day, amount ->
                                    if (amount >= (habit.habit.details.target ?: 0)) celebrate(habit.id, day)
                                    onSetAmount(habit.id, day, amount)
                                },
                                onOpen = { onOpenStats(habit.id) },
                                onEdit = { onOpenForm(habit.id) },
                                onDelete = { deleting = habit },
                            )
                        }
                    }
                    Button(
                        onClick = { onOpenForm(null) },
                        enabled = state.canAdd,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.habits_add))
                    }
                    if (!state.canAdd) Text(stringResource(R.string.habits_limit, MAX_HABITS))
                }
            }
            Confetti(completedDays, Modifier.matchParentSize())
        }
    }

    deleting?.let { habit ->
        val close = { deleting = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.habits_delete_title)) },
            text = { Text(stringResource(R.string.habits_delete_text, habit.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(habit.id)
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
    }
}

@Composable
internal fun daysText(weekdays: Set<DayOfWeek>): String =
    if (weekdays.size == DayOfWeek.entries.size) {
        stringResource(R.string.habits_every_day)
    } else {
        weekInOrder().filter { it in weekdays }.joinToString { it.shortName() }
    }

/** Starts on Sunday or Monday, depending on the phone's region. */
internal fun weekInOrder(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return List(DayOfWeek.entries.size) { first.plus(it.toLong()) }
}

internal fun DayOfWeek.shortName(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())
