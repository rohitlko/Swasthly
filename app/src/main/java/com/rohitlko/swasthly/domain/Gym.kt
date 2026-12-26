package com.rohitlko.swasthly.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

// The "key" is what gets stored in Firestore. Never change one after launch.
enum class BodyPart(val key: String) {
    Chest("chest"),
    Back("back"),
    Shoulders("shoulders"),
    Biceps("biceps"),
    Triceps("triceps"),
    Forearms("forearms"),
    Core("core"),
    Legs("legs"),
    Glutes("glutes"),
    Calves("calves"),
    FullBody("full_body"),
    Cardio("cardio"),
    Stretching("stretching"),
}

enum class Equipment(val key: String) {
    None("none"),
    Dumbbell("dumbbell"),
    Barbell("barbell"),
    Machine("machine"),
    Cable("cable"),
    Kettlebell("kettlebell"),
    Band("band"),
    Other("other"),
}

data class Exercise(
    /** "repdb:<id>" for the built-in list, "own:<id>" for the user's own. */
    val key: String,
    val name: String,
    val bodyPart: BodyPart,
    /** Null for the user's own exercises. */
    val equipment: Equipment? = null,
    /** Held or done for some time, instead of counting repetitions. */
    val isTimed: Boolean = false,
    val muscles: List<String> = emptyList(),
    val otherMuscles: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val tips: List<String> = emptyList(),
    val otherNames: List<String> = emptyList(),
    /** One picture, or the start and end of the movement. */
    val pictures: List<String> = emptyList(),
    /** How hard it is: times the energy used at rest. Null for the user's own exercises. */
    val met: Double? = null,
)

/** An exercise in a workout, with its target. */
data class PlannedExercise(
    val exerciseKey: String,
    val name: String,
    val bodyPart: BodyPart,
    val sets: Int,
    /** Null for timed exercises. */
    val reps: IntRange?,
    /** Null for exercises with repetitions. */
    val seconds: Int?,
    val weightKg: Double? = null,
    val restSeconds: Int? = null,
)

data class Workout(
    /** Empty until it's saved for the first time. */
    val id: String,
    val name: String,
    val exercises: List<PlannedExercise>,
    val createdAtMillis: Long,
)

/** Which workout to do on which weekday, starting from a date. Missing weekdays are rest days. */
data class WeekPlan(val from: LocalDate, val workoutIds: Map<DayOfWeek, String>)

/** What was really done. */
data class LoggedSet(
    /** Null for timed exercises. */
    val reps: Int?,
    /** Null for exercises with repetitions. */
    val seconds: Int?,
    val weightKg: Double? = null,
    /** When it was finished. Null if it was filled in later. */
    val atMillis: Long? = null,
)

data class DayExercise(
    val exercise: PlannedExercise,
    val isDone: Boolean = false,
    val sets: List<LoggedSet> = emptyList(),
) {
    val isStarted: Boolean get() = isDone || sets.isNotEmpty()
}

/** A date the user chose a workout for or ticked something on. Without exercises, it's a rest day. */
data class SavedDay(
    val date: LocalDate,
    val workoutId: String?,
    val name: String,
    val exercises: List<DayExercise>,
    /** Only if the user corrected the workout time. */
    val minutes: Int? = null,
    /** Estimated when it was saved, with the user's weight at that time. */
    val calories: Int? = null,
)

/** What to show for a date. */
data class DayPlan(
    val date: LocalDate,
    val workoutId: String?,
    val name: String,
    val exercises: List<DayExercise>,
    /** False if it comes from the weekly plan. */
    val isSaved: Boolean,
    val minutes: Int? = null,
    val calories: Int? = null,
) {
    val isRest: Boolean get() = exercises.isEmpty()
    /** The user's own correction, or else measured. Null if nothing was done yet. */
    val shownMinutes: Int? get() = minutes ?: workoutMinutes(exercises)
    val nextExercise: DayExercise? get() = exercises.firstOrNull { !it.isDone }
    val doneCount: Int get() = exercises.count { it.isDone }
    val isStarted: Boolean get() = exercises.any { it.isStarted }
    val isComplete: Boolean get() = !isRest && doneCount == exercises.size
    val bodyParts: List<BodyPart> get() = exercises.map { it.exercise }.bodyParts()
    val doneBodyParts: List<BodyPart> get() = exercises.filter { it.isStarted }.map { it.exercise }.bodyParts()
}

fun List<PlannedExercise>.bodyParts(): List<BodyPart> = map { it.bodyPart }.distinct()

/** A sensible start that the user can change. */
fun Exercise.withUsualTarget() = PlannedExercise(
    exerciseKey = key,
    name = name,
    bodyPart = bodyPart,
    sets = if (bodyPart == BodyPart.Cardio) 1 else 3,
    reps = if (isTimed) null else 8..12,
    seconds = when {
        !isTimed -> null
        bodyPart == BodyPart.Cardio -> 600
        else -> 30
    },
    restSeconds = when {
        bodyPart == BodyPart.Cardio -> null
        isTimed -> 30
        else -> 90
    },
)

/**
 * Null if nothing was planned. Older week plans are kept, so past dates still show what was
 * planned at that time.
 */
fun planFor(
    date: LocalDate,
    today: LocalDate,
    saved: SavedDay?,
    schedule: List<WeekPlan>,
    workouts: List<Workout>,
): DayPlan? {
    if (saved != null) {
        // Until something is ticked or logged, coming days follow changes to the workout.
        val isUntouched = date >= today && saved.exercises.none { it.isStarted }
        val current = workouts.find { it.id == saved.workoutId }.takeIf { isUntouched }
        return if (current != null) {
            current.toPlan(date, isSaved = true)
        } else {
            DayPlan(date, saved.workoutId, saved.name, saved.exercises, true, saved.minutes, saved.calories)
        }
    }
    val week = schedule.filter { it.from <= date }.maxByOrNull { it.from } ?: return null
    if (week.workoutIds.isEmpty()) return null
    return workouts.find { it.id == week.workoutIds[date.dayOfWeek] }?.toPlan(date, isSaved = false)
        ?: DayPlan(date, null, "", emptyList(), isSaved = false)
}

private fun Workout.toPlan(date: LocalDate, isSaved: Boolean) =
    DayPlan(date, id, name, exercises.map { DayExercise(it) }, isSaved)

private const val MAX_WEEK_PLANS = 100

/** Changes the plan from today on, and leaves the past alone. */
fun List<WeekPlan>.changedFrom(today: LocalDate, workoutIds: Map<DayOfWeek, String>): List<WeekPlan> =
    (filter { it.from < today }.sortedBy { it.from } + WeekPlan(today, workoutIds)).takeLast(MAX_WEEK_PLANS)

fun List<WeekPlan>.current(today: LocalDate): Map<DayOfWeek, String> =
    filter { it.from <= today }.maxByOrNull { it.from }?.workoutIds.orEmpty()

fun weekOf(date: LocalDate): List<LocalDate> {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..6L).map(monday::plusDays)
}

/** Whole weeks, so it starts and ends with a few days of the months next to it. */
fun calendarOf(month: YearMonth): List<LocalDate> {
    val first = weekOf(month.atDay(1)).first()
    val last = weekOf(month.atEndOfMonth()).last()
    return generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.toList()
}
