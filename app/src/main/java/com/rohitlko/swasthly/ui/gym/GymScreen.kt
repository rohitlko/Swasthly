package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.bodyParts
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.totals
import com.rohitlko.swasthly.domain.weekOf
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.Confetti
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.components.SlidingMonth
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.Month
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
    onBack: (() -> Unit)?,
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
    onBack: (() -> Unit)?,
) {
    /** Waiting for the user to agree that what they logged will be lost. */
    var replacing by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun askFirst(change: () -> Unit) {
        if (state.selectedPlan?.isStarted == true) replacing = change else change()
    }
    var isChoosing by remember { mutableStateOf(false) }
    val actions = DayActions(onSetDone, onAllDone, { isChoosing = true }, onOpenPlan, onOpenExercise, onLog, onSetMinutes)
    AppPage(
        title = stringResource(R.string.gym_title),
        onBack = onBack,
        actions = {
            TextButton(onOpenExercises) { Text(stringResource(R.string.gym_exercises)) }
            TextButton(onOpenPlan) { Text(stringResource(R.string.gym_plan)) }
        },
        bottomBar = { RestBar(state.rest, onAddRest, onSkipRest, onRestOver) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                    view == GymView.Week -> WeekList(state, units) {
                        onSelect(it)
                        onViewChange(GymView.Day)
                    }
                    else -> {
                        if (view == GymView.Day) {
                            WeekStrip(state, onSelect)
                        } else {
                            TotalsRow(state.plans.values.filter { YearMonth.from(it.date) == state.month }, units)
                            MonthOverview(state, onSelect)
                            Text(
                                state.selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale())),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        AnimatedContent(
                            targetState = state.selected,
                            transitionSpec = { slideInTime(isLater = targetState > initialState) },
                            label = "day",
                        ) { DayPanel(it, state, units, actions) }
                    }
                }
            }
            Confetti(finishedWorkouts(state), Modifier.matchParentSize())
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
    PeriodHeader(
        title = title,
        onPrevious = { onSelect(moved(-1)) },
        onNext = { onSelect(moved(1)) },
        onToday = { onSelect(state.today) }.takeIf { selected != state.today },
    )
}

/** Goes up when the last exercise of the day on the page is finished, also while its sets were being logged. */
@Composable
private fun finishedWorkouts(state: GymState): Int {
    var count by remember { mutableIntStateOf(0) }
    val isComplete = state.selectedPlan?.isComplete == true
    var before by rememberSaveable(state.selected, state.isLoading) { mutableStateOf(isComplete) }
    LaunchedEffect(state.selected, state.isLoading, isComplete) {
        if (isComplete && !before) count++
        before = isComplete
    }
    return count
}

/** Monday to Sunday, each with a ring that shows how much was done. */
@Composable
private fun WeekStrip(state: GymState, onSelect: (LocalDate) -> Unit) = AnimatedContent(
    targetState = weekOf(state.selected).first(),
    transitionSpec = { slideInTime(isLater = targetState > initialState) },
    label = "week",
) { monday ->
    Row(Modifier.fillMaxWidth()) {
        weekOf(monday).forEach { date ->
            val plan = state.plans[date]
            val scheme = MaterialTheme.colorScheme
            val spoken = dayDescription(date, plan)
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (date == state.selected) scheme.secondaryContainer else Color.Transparent)
                    .selectable(selected = date == state.selected, onClick = { onSelect(date) })
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        selected = date == state.selected
                        onClick {
                            onSelect(date)
                            true
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale()),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (date == state.today) FontWeight.Black else FontWeight.Medium,
                    color = if (date == state.today) scheme.primary else scheme.onSurface,
                )
                WorkoutRing(date, plan, state.today, Modifier.size(26.dp))
            }
        }
    }
}

/** Full with a tick when everything was done. */
@Composable
private fun WorkoutRing(date: LocalDate, plan: DayPlan?, today: LocalDate, modifier: Modifier) = TickMark(
    when (plan.status()) {
        DayStatus.Nothing -> HabitDay.NotPlanned
        DayStatus.Done -> HabitDay.Done
        DayStatus.Started -> HabitDay.Open
        DayStatus.Planned -> if (date < today) HabitDay.Missed else HabitDay.Open
    },
    modifier,
    progress = plan?.takeIf { !it.isRest }?.let { it.doneCount / it.exercises.size.toFloat() } ?: 0f,
)

/** What was done in the week or month. */
@Composable
private fun TotalsRow(plans: Collection<DayPlan>, units: Units) {
    val totals = remember(plans) { plans.totals() }
    val tiles = if (isDarkTheme()) DarkTiles else LightTiles
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Total(totals.workouts, R.string.gym_stat_workouts, tiles.weight)
        Total(totals.minutes, R.string.gym_stat_minutes, tiles.workout)
        Total(liftedNumber(totals.liftedKg, units), units.liftedText(), tiles.habits)
    }
}

@Composable
private fun RowScope.Total(value: Int, @StringRes name: Int, colors: TileColors) = Column(
    Modifier
        .weight(1f)
        .fillMaxHeight()
        .clip(CardShape)
        .background(colors.background)
        // Read out as one item.
        .semantics(mergeDescendants = true) {}
        .padding(horizontal = 6.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        stringResource(R.string.calories_number, countingTo(value, startsAtZero = true)),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        stringResource(name),
        style = MaterialTheme.typography.labelMedium,
        color = colors.content,
        textAlign = TextAlign.Center,
    )
}

/** Rings show how much was done, and dots which body parts. */
@Composable
private fun MonthOverview(state: GymState, onSelect: (LocalDate) -> Unit) = AppCard {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekdayLetters()
        SlidingMonth(state.month) { month ->
            Column {
                calendarOf(month).chunked(7).forEach { week ->
                    Row {
                        week.forEach { date ->
                            MonthDay(
                                date, state, onSelect,
                                Modifier
                                    .weight(1f)
                                    .alpha(if (YearMonth.from(date) == month) 1f else 0.4f),
                            )
                        }
                    }
                }
            }
        }
        val groups = state.plans.values.filter { YearMonth.from(it.date) == state.month }
            .flatMap { it.bodyParts }.map { it.group() }.distinct().sorted()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEach {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(it, 8.dp)
                    Text(
                        stringResource(it.text),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthDay(date: LocalDate, state: GymState, onSelect: (LocalDate) -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val plan = state.plans[date]
    val isDone = plan.status() == DayStatus.Done
    val part = plan?.takeIf { !it.isRest }?.let { it.doneCount / it.exercises.size.toFloat() }
    val spoken = dayDescription(date, plan)
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (date == state.selected) scheme.secondaryContainer else Color.Transparent)
            .selectable(selected = date == state.selected, onClick = { onSelect(date) })
            .clearAndSetSemantics {
                contentDescription = spoken
                selected = date == state.selected
                onClick {
                    onSelect(date)
                    true
                }
            }
            .padding(vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .drawBehind {
                    if (part == null) return@drawBehind
                    if (isDone) return@drawBehind drawCircle(scheme.primary)
                    val line = 3.dp.toPx()
                    val corner = Offset(line / 2, line / 2)
                    val area = Size(size.width - line, size.height - line)
                    drawArc(scheme.outlineVariant, 0f, 360f, false, corner, area, style = Stroke(line))
                    if (part > 0) drawArc(scheme.primary, -90f, 360 * part, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (date == state.today) FontWeight.Black else FontWeight.Medium,
                color = if (isDone) scheme.onPrimary else if (date == state.today) scheme.primary else scheme.onSurface,
            )
        }
        Row(Modifier.height(5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            plan?.bodyParts.orEmpty().map { it.group() }.distinct().take(4).forEach { Dot(it, 5.dp) }
        }
    }
}

@Composable
private fun Dot(group: BodyGroup, size: Dp) = Box(
    Modifier
        .size(size)
        .clip(CircleShape)
        .background(group.colors().content),
)

@Composable
internal fun WeekdayLetters() {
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

private enum class DayStatus { Nothing, Planned, Started, Done }

private fun DayPlan?.status() = when {
    this == null || isRest -> DayStatus.Nothing
    isComplete -> DayStatus.Done
    isStarted -> DayStatus.Started
    else -> DayStatus.Planned
}

@Composable
private fun WeekList(state: GymState, units: Units, onOpen: (LocalDate) -> Unit) {
    val week = weekOf(state.selected)
    TotalsRow(week.mapNotNull { state.plans[it] }, units)
    week.forEachIndexed { index, date ->
        val plan = state.plans[date]
        Entering(index) {
            if (plan == null || plan.isRest) FreeDay(date, plan, date == state.today) { onOpen(date) }
            else WorkoutDay(date, plan, state.today) { onOpen(date) }
        }
    }
}

/** A slim line, so the workouts stand out. */
@Composable
private fun FreeDay(date: LocalDate, plan: DayPlan?, isToday: Boolean, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(1.dp, if (isToday) scheme.primary else scheme.outlineVariant, CardShape)
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(date.format("EEE d"), fontWeight = FontWeight.SemiBold, color = if (isToday) scheme.primary else scheme.onSurface)
        Text(
            stringResource(if (plan == null) R.string.gym_nothing_title else R.string.gym_rest_title),
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WorkoutDay(date: LocalDate, plan: DayPlan, today: LocalDate, onOpen: () -> Unit) =
    AppCard(onClick = onOpen, isHighlighted = date == today) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.widthIn(min = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.format("EEE"), style = MaterialTheme.typography.labelLarge)
                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                BodyPartTags(plan.bodyParts)
                if (plan.isStarted) {
                    Text(
                        stringResource(R.string.gym_progress, plan.doneCount, plan.exercises.size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            WorkoutRing(date, plan, today, Modifier.size(36.dp))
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
