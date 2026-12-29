package com.rohitlko.swasthly.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

const val USUAL_STEP_GOAL = 8_000
const val STEP_GOAL_CHANGE = 500
val STEP_GOALS = 1_000..40_000

/**
 * The first day whose steps are complete. Health Connect only shares what is at most 30 days older than
 * the moment it was allowed, so the day at the edge would be cut in half.
 */
fun firstStepsDay(allowedOn: LocalDate): LocalDate = allowedOn.minusDays(29)

/** How much earlier to look, to see whether steps were already counted before a period. */
private const val LOOK_BACK_DAYS = 7L

/** The days to read for a chart, or null if Health Connect shares none of them. */
fun stepsToRead(dates: Dates, before: Dates?, firstDay: LocalDate, today: LocalDate): Dates? {
    val from = maxOf((before ?: dates).from.minusDays(LOOK_BACK_DAYS), firstDay)
    val to = minOf(dates.to, today)
    return if (from > to) null else Dates(from, to)
}

/**
 * Whether [dates] can be compared with. If counting only started somewhere in between, or on the first
 * day, it would look as if the user suddenly walked more.
 */
fun Map<LocalDate, Int>.isCountedBefore(dates: Dates): Boolean = keys.any { it < dates.from }

/** How many days had steps in a month, and how many steps on average. Today isn't over, so it doesn't count. */
data class StepsAverage(val steps: Int, val days: Int)

fun averageSteps(days: Map<LocalDate, Int>, month: YearMonth, today: LocalDate): StepsAverage? {
    val counted = days.filter { (day, steps) -> steps > 0 && day < today && YearMonth.from(day) == month }.values
    return if (counted.isEmpty()) null else StepsAverage(counted.average().roundToInt(), counted.size)
}
