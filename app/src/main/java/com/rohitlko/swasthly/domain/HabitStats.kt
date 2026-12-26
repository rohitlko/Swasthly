package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.habits.Habit
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

/** Planned days that are over, or already done: an open today doesn't count yet. */
data class HabitScore(val done: Int, val planned: Int) {
    /** From 0 to 100, or null if nothing was planned. */
    val percent: Int? get() = if (planned == 0) null else Math.round(done * 100f / planned)
}

private fun Habit.scoreOf(days: Sequence<LocalDate>, today: LocalDate): HabitScore {
    val statuses = days.map { statusOf(it, today) }.groupingBy { it }.eachCount()
    val done = statuses[HabitDay.Done] ?: 0
    return HabitScore(done, done + (statuses[HabitDay.Missed] ?: 0))
}

private fun daysBetween(first: LocalDate, last: LocalDate) =
    generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }

/** The first day that says something about this habit. */
fun Habit.firstDay(today: LocalDate): LocalDate =
    listOfNotNull(createdOn, doneDates.minOrNull(), amounts.keys.minOrNull(), today).min()

fun Habit.totalScore(today: LocalDate): HabitScore = scoreOf(daysBetween(firstDay(today), today), today)

/** January to December. */
fun Habit.monthScores(year: Int, today: LocalDate): List<HabitScore> = (1..12).map {
    val month = YearMonth.of(year, it)
    scoreOf(daysBetween(month.atDay(1), minOf(month.atEndOfMonth(), today)), today)
}

data class HabitAmounts(val total: Long, val days: Int) {
    val average: Int get() = Math.round(total / days.toDouble()).toInt()
}

/** Only what was really logged, or null if that's nothing yet. */
fun Habit.loggedAmounts(): HabitAmounts? =
    amounts.values.filter { it > 0 }.takeIf { it.isNotEmpty() }?.let { HabitAmounts(it.sumOf(Int::toLong), it.size) }

/** Whole weeks, Monday first, so the first and last can have days of the years next to it. */
fun weeksOf(year: Int): List<List<LocalDate>> {
    val start = weekOf(Year.of(year).atDay(1)).first()
    val end = LocalDate.of(year, 12, 31)
    return generateSequence(start) { it.plusWeeks(1) }.takeWhile { it <= end }.map(::weekOf).toList()
}
