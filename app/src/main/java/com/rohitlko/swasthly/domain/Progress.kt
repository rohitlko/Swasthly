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

/**
 * The period before, to compare with. Three months have none, because every food is one read.
 * @param back as in [periodOf]
 */
fun periodBefore(range: ProgressRange, today: LocalDate, back: Int): Dates? =
    if (range == ProgressRange.ThreeMonths) null else periodOf(range, today, back + 1)

/** Only as many days as [current] has had until [today], so that half a week isn't compared with a whole one. */
fun Dates.upToSamePoint(current: Dates, today: LocalDate): Dates =
    if (today !in current) this
    else Dates(from, minOf(to, from.plusDays(ChronoUnit.DAYS.between(current.from, today))))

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

/**
 * A day before the habit existed was never planned, also if an even older day was ticked later.
 * Today is open until it's over.
 */
fun Habit.statusOf(day: LocalDate, today: LocalDate): HabitDay {
    val start = createdOn ?: doneDates.minOrNull()
    return when {
        day in doneDates -> HabitDay.Done
        day.dayOfWeek !in weekdays || start != null && day < start -> HabitDay.NotPlanned
        day >= today -> HabitDay.Open
        else -> HabitDay.Missed
    }
}

/** On how many of its planned days the habit was done. An open today isn't counted. */
fun Habit.shareIn(dates: Dates, today: LocalDate): DayShare {
    val done = dates.days.count { it in doneDates && it.dayOfWeek in weekdays }
    return DayShare(done, done + dates.days.count { statusOf(it, today) == HabitDay.Missed })
}

/** Any past day the habit is for, also from before it was added. Something already ticked can always be unticked. */
fun Habit.canTick(day: LocalDate, today: LocalDate): Boolean =
    day <= today && (day in doneDates || day.dayOfWeek in weekdays)

/** Whether ticking this habit makes [day] complete. */
fun List<Habit>.isCompletedBy(habitId: String, day: LocalDate, today: LocalDate): Boolean {
    if (none { it.id == habitId && day !in it.doneDates }) return false
    val after = map { if (it.id == habitId) it.copy(doneDates = it.doneDates + day) else it }
    return after.shareOf(day, today)?.let { it.done == it.planned } == true
}

/** How much the + button adds: small enough to be exact, big enough to need only a few taps. */
fun addStep(target: Int): Int = when {
    target <= 12 -> 1
    target <= 120 -> 5
    else -> {
        val tenth = target / 10
        val size = 10.0.pow(floor(log10(tenth.toDouble()))).toInt()
        listOf(5, 2, 1).first { it * size <= tenth } * size
    }
}

data class DayShare(val done: Int, val planned: Int)

/** How much of a day's habits was done, or null if none was planned. */
fun List<Habit>.shareOf(day: LocalDate, today: LocalDate): DayShare? {
    val planned = map { it.statusOf(day, today) }.filter { it != HabitDay.NotPlanned }
    return DayShare(planned.count { it == HabitDay.Done }, planned.size).takeIf { planned.isNotEmpty() }
}

/** Counts the days in a row on which every planned habit was done. Days without one are skipped. */
fun List<Habit>.sharedStreaks(today: LocalDate): HabitStreaks {
    var day = flatMap { it.doneDates }.minOrNull() ?: return HabitStreaks(current = 0, best = 0)
    var current = 0
    var best = 0
    while (day <= today) {
        val share = shareOf(day, today)
        if (share != null) {
            // Today can't break a streak before it's over.
            if (share.done == share.planned) current++ else if (day != today) current = 0
            best = maxOf(best, current)
        }
        day = day.plusDays(1)
    }
    return HabitStreaks(current, best)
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
