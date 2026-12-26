package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.weekOf
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class GymView(@StringRes val text: Int) {
    Day(R.string.gym_day),
    Week(R.string.gym_week),
    Month(R.string.gym_month),
}

@Composable
fun GymScreen(
    units: Units,
    onOpenPlan: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenExercise: (key: String) -> Unit,
    onLog: (LocalDate, key: String) -> Unit,
    onBack: () -> Unit,
    viewModel: GymViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    var view by rememberSaveable { mutableStateOf(GymView.Day) }
    GymContent(
        state = state,
        view = view,
        units = units,
        onViewChange = { view = it },
        onSelect = viewModel::select,
        onSetDone = viewModel::setDone,
        onAllDone = viewModel::setAllDone,
        onChooseWorkout = viewModel::chooseWorkout,
        onFollowPlan = viewModel::followWeeklyPlan,
        onOpenPlan = onOpenPlan,
        onOpenExercises = onOpenExercises,
        onOpenExercise = onOpenExercise,
        onLog = onLog,
        onSetMinutes = viewModel::setMinutes,
        onAddRest = viewModel::addRest,
        onSkipRest = viewModel::skipRest,
        onRestOver = viewModel::finishRest,
        onBack = onBack,
    )
}

@Composable
fun GymContent(
    state: GymState,
    view: GymView,
    units: Units,
    onViewChange: (GymView) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onSetDone: (LocalDate, index: Int, isDone: Boolean) -> Unit,
    onAllDone: (LocalDate) -> Unit,
    onChooseWorkout: (LocalDate, Workout?) -> Unit,
    onFollowPlan: (LocalDate) -> Unit,
    onOpenPlan: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenExercise: (key: String) -> Unit,
    onLog: (LocalDate, key: String) -> Unit,
    onSetMinutes: (LocalDate, Int?) -> Unit,
    onAddRest: (seconds: Int) -> Unit,
    onSkipRest: () -> Unit,
    onRestOver: () -> Unit,
    onBack: () -> Unit,
) {
    /** Waiting for the user to agree that what they logged will be lost. */
    var replacing by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun askFirst(change: () -> Unit) {
        if (state.selectedPlan?.isStarted == true) replacing = change else change()
    }
    var isChoosing by remember { mutableStateOf(false) }
    val actions = DayActions(onSetDone, onAllDone, { isChoosing = true }, onOpenPlan, onOpenExercise, onLog, onSetMinutes)
    GymPage(
        title = stringResource(R.string.gym_title),
        onBack = onBack,
        actions = {
            TextButton(onOpenExercises) { Text(stringResource(R.string.gym_exercises)) }
            TextButton(onOpenPlan) { Text(stringResource(R.string.gym_plan)) }
        },
        bottomBar = { RestBar(state.rest, onAddRest, onSkipRest, onRestOver) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ViewPicker(view, onViewChange)
            PeriodHeader(state, view, onSelect)
            FormError(state.error)
            when {
                state.isLoading || state.hasFailed -> GymNotShown(state.isLoading)
                view == GymView.Week -> WeekList(state) {
                    onSelect(it)
                    onViewChange(GymView.Day)
                }
                else -> {
                    if (view == GymView.Day) WeekStrip(state, onSelect) else MonthCalendar(state, onSelect)
                    if (view == GymView.Month) {
                        Text(
                            state.selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale())),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    DayPanel(state, units, actions)
                }
            }
        }
    }
    if (isChoosing) {
        WorkoutSheet(
            workouts = state.workouts,
            onChoose = {
                isChoosing = false
                askFirst { onChooseWorkout(state.selected, it) }
            },
            onFollowPlan = if (state.selectedPlan?.isSaved == true) {
                {
                    isChoosing = false
                    askFirst { onFollowPlan(state.selected) }
                }
            } else {
                null
            },
            onOpenPlan = {
                isChoosing = false
                onOpenPlan()
            },
            onDismiss = { isChoosing = false },
        )
    }
    replacing?.let { change ->
        ConfirmDialog(
            title = R.string.gym_lose_title,
            text = stringResource(R.string.gym_lose_text),
            confirm = R.string.gym_replace,
            onConfirm = {
                replacing = null
                change()
            },
            onDismiss = { replacing = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewPicker(view: GymView, onChange: (GymView) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        GymView.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == view,
                onClick = { onChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, GymView.entries.size),
                icon = {},
            ) {
                Text(stringResource(option.text))
            }
        }
    }
}

/** The period on screen, with arrows to the one before and after it. */
@Composable
private fun PeriodHeader(state: GymState, view: GymView, onSelect: (LocalDate) -> Unit) {
    val selected = state.selected
    val title = when (view) {
        GymView.Day -> selected.format(DateTimeFormatter.ofPattern("EEE, d MMMM", locale()))
        GymView.Week -> {
            val week = weekOf(selected)
            val format = DateTimeFormatter.ofPattern("d MMM", locale())
            "${week.first().format(format)} – ${week.last().format(format)}"
        }
        GymView.Month -> selected.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale()))
    }
    fun moved(by: Long) = when (view) {
        GymView.Day -> selected.plusDays(by)
        GymView.Week -> selected.plusWeeks(by)
        GymView.Month -> selected.plusMonths(by)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (selected != state.today) {
            TextButton({ onSelect(state.today) }) { Text(stringResource(R.string.gym_today)) }
        }
        IconAction(R.drawable.ic_chevron_left, stringResource(R.string.gym_previous), { onSelect(moved(-1)) })
        IconAction(R.drawable.ic_chevron_right, stringResource(R.string.gym_next), { onSelect(moved(1)) })
    }
}

@Composable
private fun WeekStrip(state: GymState, onSelect: (LocalDate) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WeekdayLetters()
        CalendarRow(weekOf(state.selected), state, onSelect)
    }
}

@Composable
private fun MonthCalendar(state: GymState, onSelect: (LocalDate) -> Unit) {
    AppCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WeekdayLetters()
            calendarOf(state.month).chunked(7).forEach { CalendarRow(it, state, onSelect, state.month) }
            Legend()
        }
    }
}

@Composable
private fun WeekdayLetters() {
    // Screen readers get the full date from each day.
    Row(Modifier.clearAndSetSemantics { }) {
        weekOf(LocalDate.now()).forEach {
            Text(
                it.dayOfWeek.getDisplayName(TextStyle.NARROW, locale()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarRow(
    days: List<LocalDate>,
    state: GymState,
    onSelect: (LocalDate) -> Unit,
    /** Dates of other months are fainter. */
    month: YearMonth? = null,
) {
    Row {
        days.forEach { date ->
            CalendarDay(
                date = date,
                status = state.plans[date].status(),
                description = dayDescription(date, state.plans[date]),
                isSelected = date == state.selected,
                isToday = date == state.today,
                onClick = { onSelect(date) },
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (month == null || YearMonth.from(date) == month) 1f else 0.4f),
            )
        }
    }
}

private enum class DayStatus { Nothing, Planned, Started, Done }

private fun DayPlan?.status() = when {
    this == null || isRest -> DayStatus.Nothing
    isComplete -> DayStatus.Done
    isStarted -> DayStatus.Started
    else -> DayStatus.Planned
}

@Composable
private fun CalendarDay(
    date: LocalDate,
    status: DayStatus,
    description: String,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(3.dp)
            .clip(CircleShape)
            .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
            .selectable(selected = isSelected, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> scheme.onPrimaryContainer
                    isToday -> scheme.primary
                    else -> scheme.onSurface
                },
            )
            StatusMark(status)
        }
    }
}

/** A tick, a half-strength dot or a ring, so it doesn't depend on colour alone. */
@Composable
private fun StatusMark(status: DayStatus) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = when (status) {
            DayStatus.Done, DayStatus.Started -> scheme.primary
            else -> Color.Transparent
        },
        contentColor = scheme.onPrimary,
        border = if (status == DayStatus.Planned) BorderStroke(1.5.dp, scheme.primary) else null,
        modifier = Modifier.size(if (status == DayStatus.Done) 12.dp else 8.dp),
    ) {
        if (status == DayStatus.Done) Icon(painterResource(R.drawable.ic_check), null, Modifier.padding(1.dp))
    }
}

@Composable
private fun Legend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf(
            DayStatus.Planned to R.string.gym_legend_planned,
            DayStatus.Started to R.string.gym_legend_started,
            DayStatus.Done to R.string.gym_legend_done,
        ).forEach { (status, text) ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusMark(status)
                Text(
                    stringResource(text),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeekList(state: GymState, onOpen: (LocalDate) -> Unit) {
    weekOf(state.selected).forEach { date ->
        val plan = state.plans[date]
        AppCard(onClick = { onOpen(date) }, isHighlighted = date == state.today) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale()),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when {
                            plan == null -> stringResource(R.string.gym_nothing_short)
                            plan.isRest -> stringResource(R.string.gym_rest_title)
                            else -> plan.name
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (plan != null && !plan.isRest) {
                        BodyPartTags(plan.bodyParts)
                        if (plan.isStarted) {
                            Text(
                                stringResource(R.string.gym_progress, plan.doneCount, plan.exercises.size),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                StatusMark(plan.status())
            }
        }
    }
}

/** For example "Monday, 28 December. Planned: Chest, Biceps". */
@Composable
private fun dayDescription(date: LocalDate, plan: DayPlan?): String {
    val day = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale()))
    val status = when (plan.status()) {
        DayStatus.Nothing -> return day
        DayStatus.Planned -> R.string.gym_legend_planned
        DayStatus.Started -> R.string.gym_legend_started
        DayStatus.Done -> R.string.gym_legend_done
    }
    val parts = plan?.bodyParts.orEmpty().map { stringResource(it.text()) }.joinToString()
    return "$day. ${stringResource(status)}: $parts"
}

@Composable
internal fun locale(): Locale = LocalConfiguration.current.locales[0]
