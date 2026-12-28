package com.rohitlko.swasthly.ui.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.STEP_GOALS
import com.rohitlko.swasthly.domain.STEP_GOAL_CHANGE
import com.rohitlko.swasthly.domain.averageSteps
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CalendarButton
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Confetti
import com.rohitlko.swasthly.ui.components.DayBar
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.HeroRing
import com.rohitlko.swasthly.ui.components.MonthCalendar
import com.rohitlko.swasthly.ui.components.RollingNumber
import com.rohitlko.swasthly.ui.components.SpacedCard
import com.rohitlko.swasthly.ui.components.StepButton
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.dayTitle
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.progress.BarChart
import com.rohitlko.swasthly.ui.progress.Muted
import com.rohitlko.swasthly.ui.theme.HeroMint
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

@Composable
fun StepsScreen(onBack: () -> Unit, viewModel: StepsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepStepsFresh(viewModel)
    LaunchedEffect(state.stepsToday, state.shown.isToday) { if (state.shown.isToday) viewModel.celebrate() }
    StepsContent(
        state = state,
        links = stepsLinks(viewModel),
        onChoose = viewModel::choose,
        onMoveMonth = viewModel::moveMonth,
        onGoalChange = viewModel::setGoal,
        onHide = viewModel::hide,
        onBack = onBack,
    )
}

/** One day's steps, the week before it, and a calendar to look back. Steps can't be typed in. */
@Composable
fun StepsContent(
    state: StepsState,
    links: StepsLinks,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onGoalChange: (Int) -> Unit,
    onHide: () -> Unit,
    onBack: () -> Unit,
) {
    var isCalendarOpen by rememberSaveable { mutableStateOf(false) }
    val isConnected = state.access == StepsAccess.Connected
    AppPage(
        title = stringResource(R.string.steps_title),
        onBack = onBack,
        actions = { if (isConnected) CalendarButton(isCalendarOpen) { isCalendarOpen = it } },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 480.dp)) {
                if (isConnected) DayBar(state.shown, onChoose, Modifier.padding(horizontal = 16.dp))
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (state.access) {
                        StepsAccess.Connected -> Connected(state, links, isCalendarOpen, onChoose, onMoveMonth, onGoalChange, onHide)
                        StepsAccess.Impossible -> EmptyNote(R.drawable.ic_habit_walk, stringResource(R.string.steps_impossible))
                        else -> Entering(0) { ConnectSteps(state, links) }
                    }
                }
            }
            Confetti(state.goalsReached, Modifier.matchParentSize())
        }
    }
}

@Composable
private fun Connected(
    state: StepsState,
    links: StepsLinks,
    isCalendarOpen: Boolean,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onGoalChange: (Int) -> Unit,
    onHide: () -> Unit,
) {
    var isChangingGoal by rememberSaveable { mutableStateOf(false) }
    MonthCalendar(
        isOpen = isCalendarOpen,
        shown = state.shown,
        progressOf = { day -> state.days[day]?.let { it / state.goal.toFloat() } },
        describe = { day -> state.days[day]?.let { stringResource(R.string.steps_count, it) } ?: stringResource(R.string.steps_unknown) },
        onChoose = onChoose,
        onMoveMonth = onMoveMonth,
    ) { MonthAverage(state) }
    FormError(R.string.steps_error.takeIf { state.hasFailed })
    Entering(0) { DayCard(state) }
    val hasNone = !state.isLoading && !state.hasFailed && state.days.isEmpty()
    if (hasNone) NoStepsYet(state, links)
    else Entering(1) { WeekCard(state) }
    Entering(2) {
        SpacedCard {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    CardTitle(R.string.steps_goal)
                    Muted(stringResource(R.string.steps_count, state.goal))
                }
                TextButton({ isChangingGoal = true }) { Text(stringResource(R.string.water_change_goal)) }
            }
        }
    }
    Entering(3) {
        Column {
            Muted(stringResource(R.string.steps_source), Modifier.padding(horizontal = 4.dp))
            FlowRow {
                if (!hasNone) TextButton(links.onOpenHealthConnect) { Text(stringResource(R.string.steps_open)) }
                TextButton(onHide) { Text(stringResource(R.string.steps_turn_off)) }
            }
        }
    }
    if (isChangingGoal) GoalDialog(state.goal, onGoalChange) { isChangingGoal = false }
}

/** The large ring on teal. */
@Composable
private fun DayCard(state: StepsState) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(heroBrush())
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val steps = state.steps
    val progress = (steps ?: 0) / state.goal.toFloat()
    // Larger letters need a larger ring.
    val size = 200.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)
    HeroRing(progress.coerceAtMost(1f), Modifier.size(size)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_habit_walk), contentDescription = null, Modifier.size(28.dp), HeroMint)
            Text(
                if (steps == null) "–" else stepsNumber(countingTo(steps, startsAtZero = true)),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                stringResource(R.string.steps_of_goal, state.goal),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
    val firstDay = state.firstDay
    when {
        steps != null && steps >= state.goal -> Tag(stringResource(R.string.water_reached_day), isAccent = true)
        state.isLoading -> OnTeal("")
        firstDay != null && state.shown.day < firstDay -> OnTeal(stringResource(R.string.steps_too_old, dateText(firstDay)))
        steps == null -> OnTeal(stringResource(if (state.shown.isToday) R.string.steps_none_today else R.string.steps_none_day))
        state.shown.isToday -> OnTeal(stringResource(R.string.steps_to_go, state.goal - steps))
        else -> OnTeal(stringResource(R.string.steps_percent, (progress * 100).toInt()))
    }
}

@Composable
private fun OnTeal(text: String) =
    Text(text, color = Color.White, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)

@Composable
private fun dateText(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMMM", locale()))

/** The chosen day and the six before it. */
@Composable
private fun WeekCard(state: StepsState) = SpacedCard {
    val days = (6L downTo 0L).map(state.shown.day::minusDays)
    var selected by remember(state.shown.day) { mutableStateOf<Int?>(null) }
    val locale = locale()
    CardTitle(R.string.steps_week)
    val spoken = days.map { day ->
        val steps = state.days[day]?.let { stringResource(R.string.steps_count, it) } ?: stringResource(R.string.steps_unknown)
        "${dayTitle(day, state.shown.today)}: $steps"
    }
    BarChart(
        values = days.map { state.days[it]?.toDouble() },
        labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) },
        goal = state.goal.toDouble(),
        selected = selected,
        selectedText = selected?.let { spoken[it].replaceFirst(": ", "\n") },
        onSelect = { selected = it },
        tickText = { "%,d".format(locale, it.roundToInt()) },
        description = spoken.joinToString(". "),
        isGlass = true,
    )
    Muted(stringResource(R.string.steps_chart_help))
}

@Composable
private fun MonthAverage(state: StepsState) {
    if (state.isLoading || state.hasFailed) return
    val average = averageSteps(state.days, state.shown.month, state.shown.today)
    val firstDay = state.firstDay
    val text = when {
        average != null -> pluralStringResource(R.plurals.steps_month_average, average.days, average.steps, average.days)
        firstDay != null && state.shown.month < YearMonth.from(firstDay) -> stringResource(R.string.steps_too_old, dateText(firstDay))
        else -> stringResource(R.string.steps_month_empty)
    }
    Muted(text, Modifier.padding(start = 4.dp, top = 8.dp))
}

@Composable
private fun GoalDialog(goal: Int, onSave: (Int) -> Unit, onClose: () -> Unit) {
    var chosen by rememberSaveable { mutableIntStateOf(goal) }
    val label = stringResource(R.string.steps_goal)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StepButton(R.drawable.ic_remove, stringResource(R.string.gym_less, label)) {
                        chosen = (chosen - STEP_GOAL_CHANGE).coerceIn(STEP_GOALS)
                    }
                    RollingNumber(chosen) {
                        Text(stepsNumber(it), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                    StepButton(R.drawable.ic_add, stringResource(R.string.gym_more, label)) {
                        chosen = (chosen + STEP_GOAL_CHANGE).coerceIn(STEP_GOALS)
                    }
                }
                Muted(stringResource(R.string.steps_goal_help))
            }
        },
        confirmButton = {
            TextButton({
                onSave(chosen)
                onClose()
            }) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}
