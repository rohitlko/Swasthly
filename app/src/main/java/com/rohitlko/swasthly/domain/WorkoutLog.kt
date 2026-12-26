package com.rohitlko.swasthly.domain

import java.time.LocalDate
import kotlin.math.roundToInt

const val MAX_LOGGED_SETS = 50
val WORKOUT_MINUTES = 1..600

/** How long a set with repetitions usually takes. */
private const val SET_SECONDS = 40

/** A longer pause was probably a break, or the app was left open. */
private const val LONGEST_REST_SECONDS = 15 * 60

// The energy used, compared to resting, for the user's own exercises.
private const val OWN_STRENGTH_MET = 3.5
private const val OWN_CARDIO_MET = 6.0
private const val OWN_STRETCHING_MET = 2.3

/** Enough sets tick the exercise off by itself. */
fun DayExercise.withSet(set: LoggedSet): DayExercise {
    if (sets.size >= MAX_LOGGED_SETS) return this
    val logged = sets + set
    return copy(sets = logged, isDone = isDone || logged.size >= exercise.sets)
}

/** Null removes the set. */
fun DayExercise.withSetChanged(index: Int, set: LoggedSet?): DayExercise {
    if (index !in sets.indices) return this
    if (set != null) return copy(sets = sets.mapIndexed { i, old -> if (i == index) set else old })
    val left = sets.filterIndexed { i, _ -> i != index }
    return copy(sets = left, isDone = left.size >= exercise.sets)
}

private val LoggedSet.workSeconds: Int get() = seconds ?: SET_SECONDS

/**
 * How long each exercise took, rests included. Measured from one set to the next. Whatever wasn't
 * logged during the workout is estimated from the plan.
 */
private fun secondsPerExercise(exercises: List<DayExercise>): List<Int> {
    val seconds = IntArray(exercises.size)
    var last: Long? = null
    exercises
        .flatMapIndexed { index, exercise -> exercise.sets.map { index to it } }
        .sortedBy { (_, set) -> set.atMillis ?: 0 }
        .forEach { (index, set) ->
            val work = set.workSeconds
            val at = set.atMillis
            if (at == null) {
                seconds[index] += work + (exercises[index].exercise.restSeconds ?: 0)
            } else {
                val sinceLast = last?.let { ((at - it) / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() } ?: work
                seconds[index] += sinceLast.coerceIn(work, work + LONGEST_REST_SECONDS)
                last = at
            }
        }
    exercises.forEachIndexed { index, day ->
        if (day.isDone && day.sets.isEmpty()) {
            val plan = day.exercise
            seconds[index] = plan.sets * ((plan.seconds ?: SET_SECONDS) + (plan.restSeconds ?: 0))
        }
    }
    return seconds.toList()
}

/** Null if nothing was done yet. */
fun workoutMinutes(exercises: List<DayExercise>): Int? {
    if (exercises.none { it.isStarted }) return null
    return (secondsPerExercise(exercises).sum() / 60.0).roundToInt().coerceIn(WORKOUT_MINUTES)
}

/**
 * Calories burnt on top of what the body uses at rest, because the daily target already includes
 * that. A rough estimate. Null if nothing was done yet.
 *
 * @param minutes the user's own correction, if any
 * @param mets by exercise key
 */
fun workoutCalories(
    exercises: List<DayExercise>,
    minutes: Int?,
    weightKg: Double,
    mets: Map<String, Double>,
): Int? {
    if (exercises.none { it.isStarted }) return null
    val seconds = secondsPerExercise(exercises)
    val scale = if (minutes == null) 1.0 else minutes * 60.0 / seconds.sum().coerceAtLeast(1)
    return exercises.zip(seconds).sumOf { (day, seconds) ->
        val met = mets[day.exercise.exerciseKey] ?: when (day.exercise.bodyPart) {
            BodyPart.Cardio -> OWN_CARDIO_MET
            BodyPart.Stretching -> OWN_STRETCHING_MET
            else -> OWN_STRENGTH_MET
        }
        (met - 1).coerceAtLeast(0.0) * weightKg * seconds * scale / 3600
    }.roundToInt()
}

/** Repetitions times weight, all added up. Sets without a weight, such as push-ups, don't count. */
fun liftedKg(exercises: List<DayExercise>): Double =
    exercises.sumOf { day -> day.sets.sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) } }

/** What was done in a week or a month. */
data class GymTotals(val workouts: Int, val minutes: Int, val liftedKg: Double)

/** Only counts workouts in which something was done. */
fun Collection<DayPlan>.totals(): GymTotals {
    val done = filter { it.isStarted }
    return GymTotals(
        workouts = done.size,
        minutes = done.sumOf { it.shownMinutes ?: 0 },
        liftedKg = done.sumOf { liftedKg(it.exercises) },
    )
}

/** One day's sets of an exercise. */
data class Session(val date: LocalDate, val sets: List<LoggedSet>)

/** Newest first. Days that were only ticked have no sets to show. */
fun List<SavedDay>.sessionsOf(exerciseKey: String): List<Session> =
    sortedByDescending { it.date }.mapNotNull { day ->
        val sets = day.exercises.filter { it.exercise.exerciseKey == exerciseKey }.flatMap { it.sets }
        if (sets.isEmpty()) null else Session(day.date, sets)
    }

/** The heaviest set. With equal weight, or none, the one with the most repetitions or time. */
fun List<Session>.bestSet(): LoggedSet? =
    flatMap { it.sets }.maxWithOrNull(compareBy({ it.weightKg ?: 0.0 }, { it.reps ?: it.seconds ?: 0 }))

/** What to suggest for the next set: like the last one, else like last time, else the plan. */
fun DayExercise.nextSet(lastTime: Session?): LoggedSet =
    (sets.lastOrNull() ?: lastTime?.sets?.first())
        // The exercise may have changed between repetitions and time.
        ?.takeIf { (it.seconds != null) == (exercise.seconds != null) }
        ?.copy(atMillis = null)
        ?: LoggedSet(exercise.reps?.first, exercise.seconds, exercise.weightKg)
