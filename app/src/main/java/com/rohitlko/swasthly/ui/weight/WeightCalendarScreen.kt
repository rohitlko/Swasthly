package com.rohitlko.swasthly.ui.weight

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.WeightSummary
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.hasReachedTarget
import com.rohitlko.swasthly.domain.weightSummary
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Confetti
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.components.SlidingMonth
import com.rohitlko.swasthly.ui.components.pulseWhenGrowing
import com.rohitlko.swasthly.ui.gym.WeekdayLetters
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.progress.Muted
import com.rohitlko.swasthly.ui.progress.RangePicker
import com.rohitlko.swasthly.ui.progress.WeightTrend
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

@Composable
fun WeightCalendarScreen(
    profile: Profile,
    onOpenReminders: () -> Unit,
    onEditProfile: () -> Unit,
    onBack: () -> Unit,
    viewModel: WeightCalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    WeightCalendarContent(
        state = state,
        profile = profile,
        onMove = viewModel::moveMonth,
        onToday = viewModel::goToToday,
        onRange = viewModel::setRange,
        onSave = { day, kg -> viewModel.save(day, kg, profile) },
        onRemove = viewModel::remove,
        onOpenReminders = onOpenReminders,
        onEditProfile = onEditProfile,
        onBack = onBack,
    )
}

/** The newest weight, the trend, and each day of a month. Tapping a day adds or corrects it. */
@Composable
fun WeightCalendarContent(
    state: WeightCalendarState,
    profile: Profile,
    onMove: (Long) -> Unit,
    onToday: () -> Unit,
    onRange: (ProgressRange) -> Unit,
    onSave: (LocalDate, Double) -> Unit,
    onRemove: (LocalDate) -> Unit,
    onOpenReminders: () -> Unit,
    onEditProfile: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    // What was just saved. It is celebrated once the panel is out of the way.
    var saved by remember { mutableStateOf<Pair<LocalDate, Boolean>?>(null) }
    var pop by remember { mutableStateOf<Pair<LocalDate, Int>?>(null) }
    var targetsReached by remember { mutableIntStateOf(0) }
    AppPage(
        stringResource(R.string.weight_calendar_title), onBack,
        actions = { IconAction(R.drawable.ic_habit_alarm, stringResource(R.string.weight_reminder), onOpenReminders) },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Entering(0) { WeightCard(state.newest, state.first, profile, { editing = state.today }, onEditProfile) }
                FormError(state.error)
                Entering(1) { Trend(state, profile, onRange) }
                Entering(2) { Month(state, profile, pop, onMove, onToday) { editing = it } }
            }
            Confetti(targetsReached, Modifier.matchParentSize())
        }
    }
    editing?.let { day ->
        val known = state.known
        // The closest earlier weight is the best guess.
        val before = known.keys.filter { it <= day }.maxOrNull()
        WeightSheet(
            title = if (day == state.today) stringResource(R.string.weight_dialog_title)
            else stringResource(R.string.weight_dialog_day, dayText(day)),
            startKg = known[before] ?: profile.weightKg,
            units = profile.units,
            onSave = { kg ->
                val latest = state.newest.latest
                val isNewest = latest == null || day >= latest.day
                val wasReached = latest != null && profile.hasReachedTarget(latest.weightKg)
                saved = day to (isNewest && !wasReached && profile.hasReachedTarget(kg))
                onSave(day, kg)
            },
            onRemove = { onRemove(day) }.takeIf { day in known },
            onClose = {
                editing = null
                saved?.let { (day, reachesTarget) ->
                    pop = day to (pop?.second ?: 0) + 1
                    if (reachesTarget) targetsReached++
                }
                saved = null
            },
        )
    }
}

/** The last month or three months as a chart. */
@Composable
private fun Trend(state: WeightCalendarState, profile: Profile, onRange: (ProgressRange) -> Unit) = AppCard {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CardTitle(R.string.weight_trend)
        RangePicker(state.range, listOf(ProgressRange.Month, ProgressRange.ThreeMonths), onRange)
        val history = state.history
        val entries = history.entries
        if (entries == null) {
            if (history.from == null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    Alignment.Center,
                ) { CircularProgressIndicator() }
            } else {
                FormError(R.string.weight_error_load)
            }
            return@Column
        }
        val dates = chartDates(history.range, state.today)
        WeightTrend(entries, dates, chartLabels(dates, history.range), profile)
    }
}

/** A date each week, or each month's name where it starts. */
@Composable
private fun chartLabels(dates: Dates, range: ProgressRange): List<String?> {
    val pattern = DateTimeFormatter.ofPattern(if (range == ProgressRange.ThreeMonths) "LLL" else "d MMM", locale())
    return dates.days.mapIndexed { index, day ->
        val isLabelled = if (range == ProgressRange.ThreeMonths) day.dayOfMonth == 1 else index % 7 == 1
        day.format(pattern).takeIf { isLabelled }
    }
}

@Composable
private fun Month(
    state: WeightCalendarState,
    profile: Profile,
    pop: Pair<LocalDate, Int>?,
    onMove: (Long) -> Unit,
    onToday: () -> Unit,
    onOpen: (LocalDate) -> Unit,
) = AppCard {
    val units = profile.units
    val isCurrent = state.month == YearMonth.from(state.today)
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PeriodHeader(
            title = state.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale())),
            onPrevious = { onMove(-1) },
            onNext = { onMove(1) }.takeIf { !isCurrent },
            onToday = onToday.takeIf { !isCurrent },
        )
        if (state.weights == null && !state.isLoading) FormError(R.string.weight_error_load)
        WeekdayLetters()
        SlidingMonth(state.month) { month ->
            // A month that slides away keeps its numbers.
            val held = remember { arrayOf(emptyMap<LocalDate, Double>()) }
            if (month == state.month && state.weights != null) held[0] = state.weights
            Days(month, held[0], state.today, units, pop, onOpen)
        }
        Muted(stringResource(R.string.weight_calendar_hint), Modifier.padding(horizontal = 4.dp))
        val summary = state.weights?.filterKeys { YearMonth.from(it) == state.month }?.weightSummary()
        if (summary != null) MonthNumbers(summary, units)
        else if (state.weights != null) Text(stringResource(R.string.weight_calendar_empty), Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun Days(
    month: YearMonth,
    weights: Map<LocalDate, Double>,
    today: LocalDate,
    units: Units,
    pop: Pair<LocalDate, Int>?,
    onOpen: (LocalDate) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    // Up or down from the weigh-in before, as the numbers show it.
    val changes = weights.toSortedMap().mapValues { shownWeight(it.value, units) }.entries.toList()
        .zipWithNext { before, now -> now.key to now.value.compareTo(before.value) }.toMap()
    calendarOf(month).chunked(7).forEach { week ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEach { day ->
                Day(
                    day = day,
                    weight = weights[day]?.let { showWeight(it, units) },
                    change = changes[day] ?: 0,
                    unit = stringResource(units.weightUnit()),
                    isToday = day == today,
                    onClick = { onOpen(day) }.takeIf { day <= today },
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (YearMonth.from(day) == month) 1f else 0.4f)
                        .pulseWhenGrowing(if (pop?.first == day) pop.second else 0),
                )
            }
        }
    }
}

@Composable
private fun Day(
    day: LocalDate,
    weight: String?,
    /** Below zero for less than the weigh-in before, above for more. */
    change: Int,
    unit: String,
    isToday: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = weightColors()
    val shape = RoundedCornerShape(10.dp)
    val date = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale()))
    val description = when {
        weight == null -> stringResource(R.string.weight_day_empty, date)
        change < 0 -> stringResource(R.string.weight_day_less, date, "$weight $unit")
        change > 0 -> stringResource(R.string.weight_day_more, date, "$weight $unit")
        else -> stringResource(R.string.weight_day, date, "$weight $unit")
    }
    Box(
        modifier = modifier
            // Higher with large text, so the arrow still fits.
            .aspectRatio(0.8f / LocalDensity.current.fontScale.coerceIn(1f, 1.5f))
            .clip(shape)
            .background(if (weight != null) colors.background else Color.Transparent)
            .then(if (isToday) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isToday) scheme.primary else scheme.onSurfaceVariant,
            )
            // Keeps its place, so all dates line up.
            Text(
                weight.orEmpty(),
                color = scheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp),
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            // Always the same colour: going up or down a little is normal.
            Box(Modifier.size(14.dp)) {
                if (change != 0) {
                    Icon(
                        painterResource(if (change < 0) R.drawable.ic_arrow_down else R.drawable.ic_arrow_up),
                        contentDescription = null,
                        tint = colors.content,
                    )
                }
            }
        }
    }
}

@Composable
private fun weightColors(): TileColors = (if (isDarkTheme()) DarkTiles else LightTiles).weight

@Composable
private fun MonthNumbers(summary: WeightSummary, units: Units) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    @Composable
    fun text(kg: Double) = weightText(showWeight(kg, units), units)
    Text(
        pluralStringResource(R.plurals.weight_month_count, summary.count, summary.count),
        Modifier.padding(horizontal = 4.dp),
        fontWeight = FontWeight.SemiBold,
    )
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MonthNumber(R.string.weight_month_average, text(summary.average))
        // From the numbers on the screen, so it always adds up.
        val change = shownWeight(summary.last, units) - shownWeight(summary.first, units)
        val amount = formatNumber(change.absoluteValue)
        val signed = weightText(if (amount == "0") "0" else if (change < 0) "−$amount" else "+$amount", units)
        MonthNumber(R.string.weight_month_change, if (summary.count < 2) "–" else signed)
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MonthNumber(R.string.weight_month_lowest, text(summary.lowest))
        MonthNumber(R.string.weight_month_highest, text(summary.highest))
    }
}

@Composable
private fun RowScope.MonthNumber(@StringRes name: Int, value: String) = Column(
    Modifier
        .weight(1f)
        .fillMaxHeight()
        .clip(RoundedCornerShape(14.dp))
        .background(weightColors().background)
        .padding(12.dp)
        // Read out as one item.
        .semantics(mergeDescendants = true) {},
) {
    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(stringResource(name), style = MaterialTheme.typography.labelMedium, color = weightColors().content)
}
