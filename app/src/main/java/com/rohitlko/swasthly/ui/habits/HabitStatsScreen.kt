package com.rohitlko.swasthly.ui.habits

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitType
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.canTick
import com.rohitlko.swasthly.domain.firstDay
import com.rohitlko.swasthly.domain.loggedAmounts
import com.rohitlko.swasthly.domain.monthScores
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.domain.totalScore
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.progress.BarChart
import com.rohitlko.swasthly.ui.progress.Muted
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** Uses the habits page's own [viewModel], so the habit is already loaded. */
@Composable
fun HabitStatsScreen(habitId: String, onEdit: () -> Unit, onBack: () -> Unit, viewModel: HabitsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    val habit = state.habits?.find { it.id == habitId }
    if (habit == null) {
        AppPage(stringResource(R.string.habits_stats_title), onBack) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .padding(16.dp),
            ) { HabitsNotShown(state.isLoading) }
        }
        return
    }
    HabitStatsContent(
        habit = habit.habit,
        streaks = habit.streaks,
        today = state.shown.today,
        error = state.error,
        onSetDone = { day, isDone -> viewModel.setDone(habitId, day, isDone) },
        onSetAmount = { day, amount -> viewModel.setAmount(habitId, day, amount) },
        onEdit = onEdit,
        onBack = onBack,
    )
}

@Composable
fun HabitStatsContent(
    habit: Habit,
    streaks: HabitStreaks,
    today: LocalDate,
    error: Int?,
    onSetDone: (day: LocalDate, isDone: Boolean) -> Unit,
    onSetAmount: (day: LocalDate, amount: Int) -> Unit,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) = HabitTheme(habit.details.color) {
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    AppPage(
        title = stringResource(R.string.habits_stats_title),
        onBack = onBack,
        actions = { TextButton(onEdit) { Text(stringResource(R.string.habits_edit_button)) } },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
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
                Header(habit)
                FormError(error)
                YearCard(habit, today, year, { year = it }, onSetDone, onSetAmount)
                Tiles(habit, streaks, today)
                MonthsCard(habit, today, year)
                AmountsCard(habit)
            }
        }
    }
}

@Composable
private fun Header(habit: Habit) = Row(
    Modifier.padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val details = habit.details
    HabitIconTile(details.icon, 72.dp, shape = CircleShape)
    Column(Modifier.weight(1f)) {
        Text(habit.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (details.description.isNotEmpty()) Muted(details.description)
        val target = details.target
        val goal = when {
            details.type == HabitType.Quit && target == null -> stringResource(R.string.habits_quit_avoid)
            details.type == HabitType.Quit -> stringResource(R.string.habits_quit_limit, withUnit(target ?: 0, details.unit))
            target != null -> withUnit(target, details.unit)
            else -> null
        }
        Muted(listOfNotNull(goal, daysText(habit.weekdays)).joinToString(" · "))
    }
}

@Composable
private fun YearCard(
    habit: Habit,
    today: LocalDate,
    year: Int,
    onYear: (Int) -> Unit,
    onSetDone: (LocalDate, Boolean) -> Unit,
    onSetAmount: (LocalDate, Int) -> Unit,
) = AppCard {
    var selected by rememberSaveable(year) { mutableStateOf<LocalDate?>(null) }
    val firstYear = remember(habit, today) { habit.firstDay(today).year }
    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$year",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconAction(
                R.drawable.ic_chevron_left, stringResource(R.string.habits_year_previous), { onYear(year - 1) },
                enabled = year > firstYear,
            )
            IconAction(
                R.drawable.ic_chevron_right, stringResource(R.string.habits_year_next), { onYear(year + 1) },
                enabled = year < today.year,
            )
        }
        AnimatedContent(
            targetState = year,
            transitionSpec = { slideInTime(isLater = targetState > initialState) },
            label = "year",
        ) { shownYear ->
            val done = habit.doneDates.count { it.year == shownYear }
            HabitGrid(
                habit = habit,
                year = shownYear,
                today = today,
                selected = selected,
                description = pluralStringResource(R.plurals.habits_grid, done, shownYear, done),
                onSelect = { selected = it.takeIf { day -> day != selected } },
            )
        }
        SelectedDay(habit, selected, today, onSetDone, onSetAmount)
    }
}

/** What happened on the tapped day, with a button to change it. */
@Composable
private fun SelectedDay(
    habit: Habit,
    day: LocalDate?,
    today: LocalDate,
    onSetDone: (LocalDate, Boolean) -> Unit,
    onSetAmount: (LocalDate, Int) -> Unit,
) = Row(
    // As high as with a button, so nothing jumps.
    Modifier
        .padding(top = 4.dp)
        .heightIn(min = 56.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (day == null) {
        Muted(stringResource(R.string.habits_grid_hint))
        return@Row
    }
    var isAsking by remember(day) { mutableStateOf(false) }
    val isDone = day in habit.doneDates
    val isCounted = habit.details.isCounted
    val isQuit = habit.details.type == HabitType.Quit
    Column(Modifier.weight(1f)) {
        Text(
            day.format(DateTimeFormatter.ofPattern("EEE, d MMMM", locale())),
            fontWeight = FontWeight.SemiBold,
        )
        val status = habit.statusOf(day, today)
        Muted(
            if (isCounted && (habit.amountOn(day) > 0 || status != HabitDay.NotPlanned)) targetText(habit, day).orEmpty()
            else stringResource(
                when (status) {
                    HabitDay.Done -> if (isQuit) R.string.habits_day_on_track else R.string.habits_day_done
                    HabitDay.Missed -> if (isQuit) R.string.habits_day_not_ticked else R.string.habits_day_missed
                    HabitDay.Open -> R.string.habits_day_open
                    HabitDay.NotPlanned -> R.string.habits_day_not_planned
                },
            ),
        )
    }
    if (habit.canTick(day, today)) {
        TextButton({ if (isCounted) isAsking = true else onSetDone(day, !isDone) }) {
            Text(
                stringResource(
                    when {
                        isCounted -> R.string.habits_day_change
                        isDone -> R.string.habits_day_untick
                        else -> R.string.habits_day_tick
                    },
                ),
            )
        }
    }
    if (isAsking) AmountDialog(habit, day, onSetAmount = { onSetAmount(day, it) }, onClose = { isAsking = false })
}

@Composable
private fun Tiles(habit: Habit, streaks: HabitStreaks, today: LocalDate) {
    val score = remember(habit, today) { habit.totalScore(today) }
    val isQuit = habit.details.type == HabitType.Quit
    val days = @Composable { count: Int -> pluralStringResource(R.plurals.habits_days, count, count) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TileRow {
            Tile(R.string.habits_current_streak, streaks.current, days, Modifier.weight(1f))
            Tile(R.string.habits_best_streak, streaks.best, days, Modifier.weight(1f))
        }
        TileRow {
            Tile(
                if (isQuit) R.string.habits_days_on_track else R.string.habits_days_done, score.done,
                { "%,d".format(locale(), it) }, Modifier.weight(1f),
            )
            Tile(
                R.string.habits_rate, score.percent ?: 0,
                { if (score.percent == null) "–" else stringResource(R.string.habits_percent, it) }, Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TileRow(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
)

/** The number counts up when the page opens. */
@Composable
private fun Tile(label: Int, value: Int, text: @Composable (Int) -> String, modifier: Modifier) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(target, tween(800), label = "count")
    AppCard(modifier.fillMaxHeight()) {
        Column(
            Modifier
                .fillMaxHeight()
                .padding(16.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            Text(
                text(shown),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MonthsCard(habit: Habit, today: LocalDate, year: Int) = AppCard {
    val locale = locale()
    val scores = remember(habit, today, year) { habit.monthScores(year, today) }
    var selected by remember(year) { mutableStateOf<Int?>(null) }
    val isQuit = habit.details.type == HabitType.Quit
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (isQuit) R.string.habits_months_quit else R.string.habits_months, year),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        val texts = scores.mapIndexed { index, score ->
            val month = Month.of(index + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale)
            val percent = score.percent ?: return@mapIndexed "$month\n${stringResource(R.string.habits_month_free)}"
            "$month\n" + stringResource(R.string.habits_month_score, percent, score.done, score.planned)
        }
        val percentFormat = stringResource(R.string.habits_percent_format)
        BarChart(
            values = scores.map { it.percent?.toDouble() },
            labels = Month.entries.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) },
            goal = null,
            selected = selected,
            selectedText = selected?.let(texts::get),
            onSelect = { selected = it },
            tickText = { percentFormat.format(locale, it.roundToInt()) },
            description = texts.filterIndexed { index, _ -> scores[index].planned > 0 }.joinToString(". ") { it.replace("\n", ": ") },
            top = 100.0,
        )
        Muted(stringResource(R.string.progress_tap_bar))
    }
}

@Composable
private fun AmountsCard(habit: Habit) {
    val logged = remember(habit) { habit.loggedAmounts() }
    if (!habit.details.isCounted || logged == null) return
    val total = "%,d %s".format(locale(), logged.total, habit.details.unit).trim()
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.habits_total), style = MaterialTheme.typography.labelLarge)
            Text(
                total,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Muted(
                pluralStringResource(
                    R.plurals.habits_average, logged.days, withUnit(logged.average, habit.details.unit), logged.days,
                ),
            )
        }
    }
}
