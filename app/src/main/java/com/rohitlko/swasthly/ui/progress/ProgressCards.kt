package com.rohitlko.swasthly.ui.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.averageIn
import com.rohitlko.swasthly.domain.mlToShown
import com.rohitlko.swasthly.domain.nutrientsPerDay
import com.rohitlko.swasthly.domain.slots
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.domain.trend
import com.rohitlko.swasthly.domain.trendChangeKg
import com.rohitlko.swasthly.domain.valueOf
import com.rohitlko.swasthly.domain.workoutMinutes
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.profile.showWeight
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** A target further away than this would squeeze the weigh-ins into a flat line. */
private const val NEAR_TARGET_KG = 4.0

@Composable
internal fun WeightProgress(all: List<WeightEntry>, period: ProgressPeriod, profile: Profile, onOpenCalendar: () -> Unit) {
    val units = profile.units
    val dates = period.dates
    val entries = all.filter { it.day in dates }.sortedBy { it.day }
    val trend = all.trend().filter { it.day in dates }
    if (entries.isEmpty()) {
        EmptyNote(R.drawable.ic_chart, stringResource(R.string.progress_empty))
    } else {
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
        var selected by remember(period) { mutableStateOf<Int?>(null) }
        val chosen = entries.find { slot(it) == selected }
        Summary(summary)
        WeightChart(
            dots = entries.map { slot(it) to shown(it.weightKg) },
            trend = trend.map { slot(it) to shown(it.weightKg) },
            labels = slotLabels(dates.days.map { Dates(it, it) }, period.range),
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
    FilledTonalButton(onOpenCalendar) { Text(stringResource(R.string.weight_calendar)) }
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
internal fun MacrosProgress(entries: List<FoodEntry>, period: ProgressPeriod) {
    val perDay = entries.nutrientsPerDay()
    val averages = listOf(
        R.string.macro_protein to perDay.mapValues { it.value.protein },
        R.string.macro_carbs to perDay.mapValues { it.value.carbs },
        R.string.macro_fat to perDay.mapValues { it.value.fat },
    ).map { (name, values) -> name to values.averageIn(period.dates, period.today) }
    if (averages.any { it.second == null }) {
        Muted(stringResource(if (perDay.isEmpty()) R.string.progress_empty else R.string.progress_no_average))
        return
    }
    Row(Modifier.fillMaxWidth()) {
        averages.forEach { (name, grams) ->
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    stringResource(R.string.macro_grams, grams!!.roundToInt()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Muted(stringResource(name))
            }
        }
    }
    Muted(stringResource(R.string.progress_macros_note))
}

@Composable
internal fun WaterProgress(record: WaterRecord, period: ProgressPeriod, goalMl: Int, units: Units) {
    // Undone drinks leave a zero behind.
    val totals = record.mlPerDay.filterValues { it > 0 }
    @Composable
    fun amount(shown: Int) =
        stringResource(if (units == Units.Metric) R.string.water_amount_ml else R.string.water_amount_oz, shown)
    // Today only counts once it's reached.
    val counted = totals.filter { (day, ml) -> day < period.today || ml >= goalMl }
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
) {
    if (values.isEmpty()) return EmptyNote(R.drawable.ic_chart, stringResource(R.string.progress_empty))
    val slots = period.dates.slots(period.range)
    val isWeekly = period.range == ProgressRange.ThreeMonths
    val summary = values.averageIn(period.dates, period.today)
        ?.let { stringResource(R.string.progress_average, amountText(it)) }
        ?: stringResource(R.string.progress_no_average)
    Summary(summary)
    extra?.let { Muted(it) }
    if (isWeekly) Muted(stringResource(R.string.progress_weekly_bars))
    var selected by remember(period) { mutableStateOf<Int?>(null) }
    val bars = slots.map { values.valueOf(it, period.today) }
    val text = selected?.let { slot ->
        val value = bars[slot]?.let { amountText(it) }
        val shown = when {
            value == null -> stringResource(R.string.progress_nothing)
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
    )
    Muted(stringResource(R.string.progress_tap_bar))
    GoalLegend(goalText)
}

@Composable
internal fun WorkoutsProgress(days: List<SavedDay>, period: ProgressPeriod) {
    val done = days.filter { day -> day.date in period.dates && day.exercises.any { it.isStarted } }
    if (done.isEmpty()) return Muted(stringResource(R.string.progress_no_workouts))
    fun minutes(day: SavedDay) = day.minutes ?: workoutMinutes(day.exercises) ?: 0
    val count = pluralStringResource(R.plurals.progress_workout_count, done.size, done.size)
    val totals = stringResource(R.string.progress_workout_totals, done.sumOf(::minutes), done.sumOf { it.calories ?: 0 })
    Summary(count)
    Muted(totals)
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
    if (habits.isEmpty()) return Muted(stringResource(R.string.progress_no_habits))
    val months = period.dates.days.groupBy { it.withDayOfMonth(1) }
    habits.forEach { habit ->
        val statuses = period.dates.days.map { habit.statusOf(it, period.today) }
        val done = period.dates.days.count { it in habit.doneDates && it.dayOfWeek in habit.weekdays }
        val planned = done + statuses.count { it == HabitDay.Missed }
        val summary = if (planned == 0) stringResource(R.string.progress_habit_none)
        else pluralStringResource(R.plurals.progress_habit_done, planned, done, planned)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(habit.name, fontWeight = FontWeight.SemiBold)
            Muted(summary)
            if (period.range == ProgressRange.ThreeMonths) {
                months.forEach { (month, days) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            month.format("LLL"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(36.dp),
                        )
                        HabitDays(days.map { habit.statusOf(it, period.today) }, 31)
                    }
                }
            } else {
                HabitDays(statuses, statuses.size)
            }
        }
    }
    val colors = habitColors()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend(R.string.progress_habit_legend_done) { habitDay(HabitDay.Done, center, 5.dp.toPx(), colors) }
        Legend(R.string.progress_habit_legend_missed) { habitDay(HabitDay.Missed, center, 5.dp.toPx(), colors) }
        Legend(R.string.progress_habit_legend_free) { habitDay(HabitDay.NotPlanned, center, 5.dp.toPx(), colors) }
    }
}

/** One mark per day. Shapes differ too, so it doesn't depend on colour alone. */
@Composable
private fun HabitDays(statuses: List<HabitDay>, columns: Int) {
    val colors = habitColors()
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(if (columns == 7) 28.dp else 12.dp),
    ) {
        val width = size.width / columns
        val radius = minOf(width * 0.4f, size.height / 2)
        statuses.forEachIndexed { index, status ->
            habitDay(status, Offset(width * (index + 0.5f), center.y), radius, colors)
        }
    }
}

private data class HabitColors(val done: Color, val other: Color)

@Composable
private fun habitColors() = HabitColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline)

private fun DrawScope.habitDay(status: HabitDay, center: Offset, radius: Float, colors: HabitColors) {
    val line = 1.5.dp.toPx()
    when (status) {
        HabitDay.Done -> drawCircle(colors.done, radius, center)
        HabitDay.Missed -> drawCircle(colors.other, radius - line / 2, center, style = Stroke(line))
        HabitDay.NotPlanned -> drawCircle(colors.other, 1.5.dp.toPx(), center)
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
