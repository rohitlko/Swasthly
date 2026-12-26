package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.habits.Habit
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

enum class ProgressRange { Week, Month, ThreeMonths }

/** Both ends are included. */
data class Dates(val from: LocalDate, val to: LocalDate) {
    val days: List<LocalDate> get() = (0..ChronoUnit.DAYS.between(from, to)).map(from::plusDays)

    /** From Monday to Sunday, but never outside these dates. */
    val weeks: List<Dates> get() = days.groupBy { weekOf(it).first() }.values.map { Dates(it.first(), it.last()) }

    operator fun contains(day: LocalDate) = day in from..to
}

/** @param back 0 is the current period, 1 the one before it. */
fun periodOf(range: ProgressRange, today: LocalDate, back: Int): Dates = when (range) {
    ProgressRange.Week -> weekOf(today.minusWeeks(back.toLong())).let { Dates(it.first(), it.last()) }
    ProgressRange.Month -> YearMonth.from(today).minusMonths(back.toLong()).let { Dates(it.atDay(1), it.atEndOfMonth()) }
    ProgressRange.ThreeMonths -> YearMonth.from(today).minusMonths(3L * back).let {
        Dates(it.minusMonths(2).atDay(1), it.atEndOfMonth())
    }
}

/** What one bar stands for. Three months of days would be too thin to read, so those are weeks. */
fun Dates.slots(range: ProgressRange): List<Dates> =
    if (range == ProgressRange.ThreeMonths) weeks else days.map { Dates(it, it) }

fun List<FoodEntry>.nutrientsPerDay(): Map<LocalDate, Nutrients> =
    groupBy { it.day }.mapValues { (_, entries) -> entries.map { it.nutrients }.total() }

/**
 * The average of the days that have a value. Days without one don't count as zero, and today
 * doesn't count because it isn't over. Null if no day is left.
 */
fun Map<LocalDate, Double>.averageIn(dates: Dates, today: LocalDate): Double? =
    filterKeys { it in dates && it < today }.values.takeIf { it.isNotEmpty() }?.average()

/** The height of a bar: the day itself, even today, or the average of a week. */
fun Map<LocalDate, Double>.valueOf(slot: Dates, today: LocalDate): Double? =
    if (slot.from == slot.to) this[slot.from] else averageIn(slot, today)

private const val TREND_DAYS = 3L

/** How many extra days the trend looks at, before and after. */
fun Dates.withTrendDays() = Dates(from.minusDays(TREND_DAYS), to.plusDays(TREND_DAYS))

/** For each weigh-in, the average of the week around it. That hides the normal ups and downs. */
fun List<WeightEntry>.trend(): List<WeightEntry> = sortedBy { it.day }.map { entry ->
    val near = filter { ChronoUnit.DAYS.between(it.day, entry.day).absoluteValue <= TREND_DAYS }
    entry.copy(weightKg = near.map { it.weightKg }.average())
}

private const val SHORTEST_TREND_DAYS = 4

/** Change along the trend, from its first to its last point. Null if it's too short to mean anything. */
fun List<WeightEntry>.trendChangeKg(): Double? {
    val first = firstOrNull() ?: return null
    if (ChronoUnit.DAYS.between(first.day, last().day) < SHORTEST_TREND_DAYS) return null
    return last().weightKg - first.weightKg
}

enum class HabitDay { Done, Missed, NotPlanned, Open }

/** A day before the habit existed was never planned, and today is open until it's over. */
fun Habit.statusOf(day: LocalDate, today: LocalDate): HabitDay {
    val start = listOfNotNull(createdOn, doneDates.minOrNull()).minOrNull()
    return when {
        day in doneDates -> HabitDay.Done
        day.dayOfWeek !in weekdays || start != null && day < start -> HabitDay.NotPlanned
        day >= today -> HabitDay.Open
        else -> HabitDay.Missed
    }
}

/** Round numbers for an axis that covers [from] to [to], about three steps apart. */
fun axisTicks(from: Double, to: Double): List<Double> {
    val span = (to - from).coerceAtLeast(0.1)
    val size = 10.0.pow(floor(log10(span / 3)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).map { it * size }.first { it >= span / 3 * 0.999 }
    val first = floor(from / step + 1e-6).toLong()
    val last = ceil(to / step - 1e-6).toLong().coerceAtLeast(first + 1)
    return (first..last).map { it * step }
}
