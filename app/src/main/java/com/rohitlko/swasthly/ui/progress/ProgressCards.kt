package com.rohitlko.swasthly.ui.progress

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.averageIn
import com.rohitlko.swasthly.domain.calculateStreaks
import com.rohitlko.swasthly.domain.isCountedBefore
import com.rohitlko.swasthly.domain.liftedKg
import com.rohitlko.swasthly.domain.macroShares
import com.rohitlko.swasthly.domain.mlToShown
import com.rohitlko.swasthly.domain.nutrientsPerDay
import com.rohitlko.swasthly.domain.shareIn
import com.rohitlko.swasthly.domain.slots
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.domain.trend
import com.rohitlko.swasthly.domain.trendChangeKg
import com.rohitlko.swasthly.domain.upToSamePoint
import com.rohitlko.swasthly.domain.valueOf
import com.rohitlko.swasthly.domain.workoutMinutes
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.food.Macros
import com.rohitlko.swasthly.ui.food.macroColors
import com.rohitlko.swasthly.ui.gym.BodyPartTags
import com.rohitlko.swasthly.ui.gym.WeekdayLetters
import com.rohitlko.swasthly.ui.gym.liftedNumber
import com.rohitlko.swasthly.ui.gym.liftedText
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.habits.HabitIconTile
import com.rohitlko.swasthly.ui.habits.HabitTheme
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.water.amountText
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** A target further away than this would squeeze the weigh-ins into a flat line. */
private const val NEAR_TARGET_KG = 4.0

@Composable
internal fun WeightProgress(all: List<WeightEntry>, period: ProgressPeriod, profile: Profile, onOpenCalendar: () -> Unit) {
    val dates = period.dates
    val latest = all.filter { it.day in dates }.maxByOrNull { it.day }
    if (latest != null) {
        val units = profile.units
        // Tenths, so it can count up to a weight such as 69.4.
        val tenths = ((if (units == Units.Metric) latest.weightKg else kgToPounds(latest.weightKg)) * 10).roundToInt()
        val shown = formatNumber(countingTo(tenths, startsAtZero = true) / 10.0)
        BigNumber("$shown ${stringResource(units.weightUnit())}", datesText(Dates(latest.day, latest.day)), null)
    }
    WeightTrend(all, dates, slotLabels(dates.days.map { Dates(it, it) }, period.range), profile)
    FilledTonalButton(onOpenCalendar) { Text(stringResource(R.string.weight_calendar)) }
}

/**
 * Every weigh-in as a dot, with the trend as a line and the target if it isn't too far away.
 * @param all also a few days before and after [dates], for the trend
 */
@Composable
internal fun WeightTrend(all: List<WeightEntry>, dates: Dates, labels: List<String?>, profile: Profile) {
    val units = profile.units
    val entries = all.filter { it.day in dates }.sortedBy { it.day }
    val trend = all.trend().filter { it.day in dates }
    if (entries.isEmpty()) {
        EmptyNote(R.drawable.ic_chart, stringResource(R.string.progress_empty))
        return
    }
    fun shown(kg: Double) = if (units == Units.Metric) kg else kgToPounds(kg)
    fun slot(entry: WeightEntry) = ChronoUnit.DAYS.between(dates.from, entry.day).toInt()
    val unit = stringResource(units.weightUnit())
    val change = trend.trendChangeKg()
    val amount = change?.let { "${formatNumber(shown(it.absoluteValue))} $unit" }
    val summary = when {
        change == null -> stringResource(R.string.progress_weight_short)
        formatNumber(shown(change.absoluteValue)) == "0" -> stringResource(R.string.progress_weight_same)
        change < 0 -> stringResource(R.string.progress_weight_less, amount.orEmpty())
        else -> stringResource(R.string.progress_weight_more, amount.orEmpty())
    }
    val target = profile.targetWeightKg
    val isNear = target != null &&
        entries.minOf { (it.weightKg - target).absoluteValue } <= NEAR_TARGET_KG
    var selected by remember(dates) { mutableStateOf<Int?>(null) }
    val chosen = entries.find { slot(it) == selected }
    if (change == null) Muted(summary) else Summary(summary)
    WeightChart(
        dots = entries.map { slot(it) to shown(it.weightKg) },
        trend = trend.map { slot(it) to shown(it.weightKg) },
        labels = labels,
        target = target?.takeIf { isNear }?.let(::shown),
        selected = chosen?.let(::slot),
        selectedText = chosen?.let {
            bubble("${showWeight(it.weightKg, units)} $unit", datesText(Dates(it.day, it.day)))
        },
        // A dot is small, so the nearest one counts.
        onSelect = { tapped ->
            selected = tapped?.let { entries.map(::slot).minBy { slot -> (slot - it).absoluteValue } }
        },
        tickText = ::formatNumber,
        description = summary,
        height = 250.dp,
    )
    Muted(stringResource(R.string.progress_tap_dot))
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend(R.string.progress_legend_weight) { drawCircle(outline, 4.dp.toPx()) }
        Legend(R.string.progress_legend_trend) {
            drawLine(primary, Offset(0f, center.y), Offset(size.width, center.y), 2.5.dp.toPx(), StrokeCap.Round)
        }
    }
    if (target != null) {
        val text = "${showWeight(target, units)} $unit"
        if (isNear) GoalLegend(stringResource(R.string.progress_goal_weight, text))
        else Muted(stringResource(R.string.progress_goal_weight_far, text))
    }
}

@Composable
internal fun CaloriesProgress(entries: List<FoodEntry>, period: ProgressPeriod, target: Int) {
    val calories = entries.nutrientsPerDay().mapValues { it.value.calories }
    DailyBars(
        values = calories,
        period = period,
        goal = target.toDouble(),
        goalText = stringResource(R.string.progress_goal_calories, target),
        amountText = { stringResource(R.string.food_calories, it.roundToInt()) },
    )
}

@Composable
internal fun ColumnScope.MacrosProgress(entries: List<FoodEntry>, period: ProgressPeriod) {
    val perDay = entries.nutrientsPerDay().filterKeys { it in period.dates }
    fun average(of: (Nutrients) -> Double) = perDay.mapValues { of(it.value) }.averageIn(period.dates, period.today)
    val calories = average { it.calories }
    if (calories == null) {
        if (perDay.isEmpty()) EmptyNote(R.drawable.ic_chart, stringResource(R.string.progress_empty))
        else Muted(stringResource(R.string.progress_no_average))
        return
    }
    val average = Nutrients(calories, average { it.protein } ?: 0.0, average { it.carbs } ?: 0.0, average { it.fat } ?: 0.0)
    // Large text needs the whole width.
    if (LocalDensity.current.fontScale > 1.2f) {
        MacroRing(average, Modifier.align(Alignment.CenterHorizontally))
        Macros(average)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            MacroRing(average, Modifier)
            Macros(average, Modifier.weight(1f))
        }
    }
    Muted(stringResource(R.string.progress_macros_note))
}

/** Each one's share of the calories. The numbers are written next to it. */
@Composable
private fun MacroRing(average: Nutrients, modifier: Modifier) {
    val colors = macroColors()
    val shares = average.macroShares()
    val protein = glidingTo((shares?.protein ?: 0) / 100f)
    val carbs = glidingTo((shares?.carbs ?: 0) / 100f)
    val fat = glidingTo((shares?.fat ?: 0) / 100f)
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Canvas(
        modifier
            .size(128.dp)
            .padding(4.dp),
    ) {
        val line = 20.dp.toPx()
        val corner = Offset(line / 2, line / 2)
        val area = Size(size.width - line, size.height - line)
        drawArc(track, 0f, 360f, false, corner, area, style = Stroke(line))
        var start = -90f
        listOf(protein to colors.protein, carbs to colors.carbs, fat to colors.fat).forEach { (share, color) ->
            val sweep = 360 * share
            // A small gap keeps neighbours apart.
            if (sweep > 3) drawArc(color, start + 1.5f, sweep - 3, false, corner, area, style = Stroke(line))
            start += sweep
        }
    }
}

/** From empty when the page opens, then from one value to the next. */
@Composable
private fun glidingTo(value: Float): Float {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(value) { shown.animateTo(value, tween(900, easing = FastOutSlowInEasing)) }
    return shown.value
}

@Composable
internal fun WaterProgress(record: WaterRecord, period: ProgressPeriod, goalMl: Int, units: Units) {
    // Undone drinks leave a zero behind.
    val totals = record.mlPerDay.filterValues { it > 0 }
    @Composable
    fun amount(shown: Int) =
        stringResource(if (units == Units.Metric) R.string.water_amount_ml else R.string.water_amount_oz, shown)
    // Today only counts once it's reached.
    val counted = totals.filter { (day, ml) -> day in period.dates && (day < period.today || ml >= goalMl) }
    DailyBars(
        values = totals.mapValues { mlToShown(it.value, units).toDouble() },
        period = period,
        goal = mlToShown(goalMl, units).toDouble(),
        goalText = stringResource(R.string.progress_goal_water, amount(mlToShown(goalMl, units))),
        amountText = { amount(it.roundToInt()) },
        extra = if (counted.isEmpty()) {
            null
        } else {
            pluralStringResource(
                R.plurals.progress_water_reached, counted.size, counted.count { it.value >= goalMl }, counted.size,
            )
        },
        isGlass = true,
    )
}

/** Steps come from Health Connect: a day without any is unknown, and very old days aren't shared. */
@Composable
internal fun StepsProgress(history: StepsHistory, period: ProgressPeriod) {
    val steps = @Composable { count: Int -> stringResource(R.string.steps_count, count) }
    // Today only counts once it's reached.
    val counted = history.perDay.filter { (day, count) -> day in period.dates && (day < period.today || count >= history.goal) }
    if (period.dates.from < history.firstDay) {
        val firstDay = history.firstDay.format(DateTimeFormatter.ofPattern("d MMMM", locale()))
        Muted(stringResource(R.string.steps_too_old, firstDay))
    }
    DailyBars(
        values = history.perDay.mapValues { it.value.toDouble() },
        period = period,
        goal = history.goal.toDouble(),
        goalText = stringResource(R.string.progress_goal_water, steps(history.goal)),
        amountText = { steps(it.roundToInt()) },
        extra = if (counted.isEmpty()) {
            null
        } else {
            pluralStringResource(
                R.plurals.progress_steps_reached, counted.size, counted.count { it.value >= history.goal }, counted.size,
            )
        },
        isGlass = true,
        before = period.before?.takeIf(history.perDay::isCountedBefore),
        nothing = R.string.steps_unknown,
        empty = R.string.progress_no_steps,
    )
}

/** The average, a bar for each day or week, and the number of the bar that was tapped. */
@Composable
private fun DailyBars(
    values: Map<LocalDate, Double>,
    period: ProgressPeriod,
    goal: Double,
    goalText: String,
    amountText: @Composable (Double) -> String,
    extra: String? = null,
    /** Bars fill up to the goal, and reaching it is marked. Not for calories: that isn't a success. */
    isGlass: Boolean = false,
    /** What to compare the average with. */
    before: Dates? = period.before,
    @StringRes nothing: Int = R.string.progress_nothing,
    @StringRes empty: Int = R.string.progress_empty,
) {
    if (values.keys.none { it in period.dates }) return EmptyNote(R.drawable.ic_chart, stringResource(empty))
    val slots = period.dates.slots(period.range)
    val isWeekly = period.range == ProgressRange.ThreeMonths
    val average = values.averageIn(period.dates, period.today)
    val summary = average?.let { stringResource(R.string.progress_average, amountText(it)) }
        ?: stringResource(R.string.progress_no_average)
    if (average == null) {
        Summary(summary)
    } else {
        val shown = countingTo(average.roundToInt(), startsAtZero = true)
        BigNumber(amountText(shown.toDouble()), stringResource(R.string.progress_a_day), summary)
        val averageBefore = before?.let { values.averageIn(it, period.today) }
        if (averageBefore != null) {
            val difference = average.roundToInt() - averageBefore.roundToInt()
            Compared(difference, amountText(difference.absoluteValue.toDouble()), beforeText(period, isSamePoint = false))
        }
    }
    extra?.let { Muted(it) }
    if (isWeekly) Muted(stringResource(R.string.progress_weekly_bars))
    var selected by remember(period) { mutableStateOf<Int?>(null) }
    val bars = slots.map { values.valueOf(it, period.today) }
    val text = selected?.let { slot ->
        val value = bars[slot]?.let { amountText(it) }
        val shown = when {
            value == null -> stringResource(nothing)
            isWeekly -> stringResource(R.string.progress_per_day, value)
            else -> value
        }
        bubble(shown, datesText(slots[slot]))
    }
    BarChart(
        values = bars,
        labels = slotLabels(slots, period.range),
        goal = goal,
        selected = selected,
        selectedText = text,
        onSelect = { selected = it },
        tickText = wholeNumber(),
        description = listOfNotNull(summary, extra, goalText).joinToString(". "),
        isGlass = isGlass,
    )
    Muted(stringResource(R.string.progress_tap_bar))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        GoalLegend(goalText)
        val reached = MaterialTheme.colorScheme.tertiary
        if (isGlass) Legend(R.string.progress_goal_reached) { drawCircle(reached, 4.dp.toPx()) }
    }
}

/** What is large, what it means, and how it is read out. */
@Composable
private fun BigNumber(number: String, label: String, spoken: String?) = FlowRow(
    if (spoken == null) Modifier.semantics(mergeDescendants = true) {}
    else Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(
        number,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.alignByBaseline(),
    )
    Muted(label, Modifier.alignByBaseline())
}

/** More or less than before, in the same calm colour either way. */
@Composable
private fun Compared(difference: Int, amount: String, before: String) = Compared(
    difference,
    when {
        difference > 0 -> stringResource(R.string.progress_more_than, amount, before)
        difference < 0 -> stringResource(R.string.progress_less_than, amount, before)
        else -> stringResource(R.string.progress_same_as, before)
    },
)

@Composable
private fun Compared(difference: Int, text: String) = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (difference != 0) {
        Icon(
            painterResource(if (difference > 0) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
    Muted(text)
}

/** @param isSamePoint for totals, where a period that isn't over is compared with as many days before */
@Composable
private fun beforeText(period: ProgressPeriod, isSamePoint: Boolean): String {
    val isWeek = period.range == ProgressRange.Week
    return stringResource(
        when {
            period.back > 0 -> if (isWeek) R.string.progress_week_before else R.string.progress_month_before
            isSamePoint -> if (isWeek) R.string.progress_last_week_so_far else R.string.progress_last_month_so_far
            else -> if (isWeek) R.string.progress_last_week else R.string.progress_last_month
        },
    )
}

@Composable
internal fun WorkoutsProgress(days: List<SavedDay>, period: ProgressPeriod, units: Units) {
    val allDone = days.filter { it.isDone }
    val done = allDone.filter { it.date in period.dates }
    val before = period.before?.upToSamePoint(period.dates, period.today)?.let { dates -> allDone.count { it.date in dates } }
    val comparison = @Composable {
        if (before != null && (before > 0 || done.isNotEmpty())) {
            val difference = done.size - before
            val amount = difference.absoluteValue
            Compared(
                difference, pluralStringResource(R.plurals.progress_workout_count, amount, amount),
                beforeText(period, isSamePoint = true),
            )
        }
    }
    if (done.isEmpty()) {
        EmptyNote(R.drawable.ic_gym, stringResource(R.string.progress_no_workouts))
        comparison()
        return
    }
    fun minutes(day: SavedDay) = day.minutes ?: workoutMinutes(day.exercises) ?: 0
    val count = pluralStringResource(R.plurals.progress_workout_count, done.size, done.size)
    val totals = stringResource(R.string.progress_workout_totals, done.sumOf(::minutes), done.sumOf { it.calories ?: 0 })
    val counted = countingTo(done.size, startsAtZero = true)
    BigNumber(pluralStringResource(R.plurals.progress_workout_count, counted, counted), "", count)
    comparison()
    Muted(totals)
    val lifted = liftedNumber(done.sumOf { liftedKg(it.exercises) }, units)
    if (lifted > 0) Muted("%,d".format(locale(), lifted) + " " + stringResource(units.liftedText()))
    // The ones trained most often come first.
    val parts = done.flatMap { day -> day.exercises.filter { it.isStarted }.map { it.exercise.bodyPart }.distinct() }
    BodyPartTags(parts.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key })
    val isDaily = period.range == ProgressRange.Week
    Muted(stringResource(if (isDaily) R.string.progress_workout_minutes else R.string.progress_workouts_weekly))
    val slots = if (isDaily) period.dates.days.map { Dates(it, it) } else period.dates.weeks
    val inSlot = slots.map { slot -> done.filter { it.date in slot } }
    var selected by remember(period) { mutableStateOf<Int?>(null) }
    val text = selected?.let { slot ->
        val chosen = inSlot[slot]
        val shown = when {
            chosen.isEmpty() -> stringResource(R.string.progress_no_workout)
            isDaily -> stringResource(
                R.string.progress_workout_totals, chosen.sumOf(::minutes), chosen.sumOf { it.calories ?: 0 },
            )
            else -> pluralStringResource(R.plurals.progress_workout_count, chosen.size, chosen.size)
        }
        bubble(shown, datesText(slots[slot]))
    }
    BarChart(
        values = inSlot.map { days -> (if (isDaily) days.sumOf(::minutes) else days.size).toDouble() },
        labels = slotLabels(slots, period.range),
        goal = null,
        selected = selected,
        selectedText = text,
        onSelect = { selected = it },
        tickText = wholeNumber(),
        description = "$count. $totals",
    )
    Muted(stringResource(R.string.progress_tap_bar))
}

@Composable
internal fun HabitsProgress(habits: List<Habit>, period: ProgressPeriod) {
    if (habits.isEmpty()) return EmptyNote(R.drawable.ic_habit, stringResource(R.string.progress_no_habits))
    val share = habits.shareIn(period.dates, period.today)
    if (share.planned > 0) {
        val spoken = pluralStringResource(R.plurals.progress_habit_done, share.planned, share.done, share.planned)
        BigNumber(
            stringResource(R.string.habits_percent, countingTo(share.percent, startsAtZero = true)),
            stringResource(R.string.progress_of_planned), "${stringResource(R.string.habits_percent, share.percent)}. $spoken",
        )
        val before = period.before?.upToSamePoint(period.dates, period.today)?.let { habits.shareIn(it, period.today) }
        if (before != null && before.planned > 0) {
            // Not the difference: "5% more" of a percentage can be read in two ways.
            Compared(
                share.percent - before.percent,
                stringResource(
                    R.string.progress_was, stringResource(R.string.habits_percent, before.percent),
                    beforeText(period, isSamePoint = true),
                ),
            )
        }
    }
    habits.forEach { habit -> HabitTheme(habit.details.color) { HabitProgress(habit, period) } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val scheme = MaterialTheme.colorScheme
        Legend(R.string.progress_habit_legend_done) { habitDay(HabitDay.Done, center, 11.dp.toPx(), scheme) }
        Legend(R.string.progress_habit_legend_missed) { habitDay(HabitDay.Missed, center, 11.dp.toPx(), scheme) }
        Legend(R.string.progress_habit_legend_free) { habitDay(HabitDay.NotPlanned, center, 11.dp.toPx(), scheme) }
    }
}

private fun List<Habit>.shareIn(dates: Dates, today: LocalDate): DayShare =
    map { it.shareIn(dates, today) }.let { all -> DayShare(all.sumOf { it.done }, all.sumOf { it.planned }) }

private val DayShare.percent: Int get() = (100f * done / planned).roundToInt()

@Composable
private fun HabitProgress(habit: Habit, period: ProgressPeriod) {
    val share = habit.shareIn(period.dates, period.today)
    val streaks = remember(habit, period.today) { calculateStreaks(habit.doneDates, habit.weekdays, period.today) }
    val summary = if (share.planned == 0) stringResource(R.string.progress_habit_none)
    else pluralStringResource(R.plurals.progress_habit_done, share.planned, share.done, share.planned)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HabitIconTile(habit.details.icon, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(habit.name, fontWeight = FontWeight.SemiBold)
                Muted(summary)
                Text(
                    stringResource(R.string.progress_streaks, streaks.current, streaks.best),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        val days = period.dates.days
        if (period.range == ProgressRange.ThreeMonths) {
            days.groupBy { it.withDayOfMonth(1) }.forEach { (month, inMonth) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        month.format("LLL"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(36.dp),
                    )
                    HabitDays(inMonth.map { habit.statusOf(it, period.today) }, 31)
                }
            }
        } else {
            if (period.range == ProgressRange.Week) WeekdayLetters()
            HabitDays(days.map { habit.statusOf(it, period.today) }, days.size)
        }
    }
}

/** One square per day. Shapes differ too, so it doesn't depend on colour alone. */
@Composable
private fun HabitDays(statuses: List<HabitDay>, columns: Int) {
    val scheme = MaterialTheme.colorScheme
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(if (columns == 7) 32.dp else 12.dp),
    ) {
        val width = size.width / columns
        val side = minOf(width * 0.85f, size.height)
        statuses.forEachIndexed { index, status -> habitDay(status, Offset(width * (index + 0.5f), center.y), side, scheme) }
    }
}

private fun DrawScope.habitDay(status: HabitDay, center: Offset, side: Float, scheme: ColorScheme) {
    val line = 1.5.dp.toPx()
    fun square(side: Float, color: Color, style: DrawStyle) = drawRoundRect(
        color, center - Offset(side / 2, side / 2), Size(side, side), CornerRadius(side * 0.25f), style,
    )
    when (status) {
        HabitDay.Done -> square(side, scheme.primary, Fill)
        HabitDay.Missed -> square(side - line, scheme.outline, Stroke(line))
        HabitDay.NotPlanned -> drawCircle(scheme.outline, 1.5.dp.toPx(), center)
        HabitDay.Open -> Unit
    }
}

@Composable
private fun Summary(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

/** The number first, then its date. */
private fun bubble(value: String, date: String) = "$value\n$date"

@Composable
private fun Legend(@StringRes text: Int, draw: DrawScope.() -> Unit) =
    Legend(stringResource(text), draw)

@Composable
private fun Legend(text: String, draw: DrawScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(18.dp, 12.dp), draw)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GoalLegend(text: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Legend(text) {
        drawLine(
            color, Offset(0f, center.y), Offset(size.width, center.y), 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())),
        )
    }
}

@Composable
private fun wholeNumber(): (Double) -> String {
    val locale = locale()
    return { "%,d".format(locale, it.roundToInt()) }
}
