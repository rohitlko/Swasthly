package com.rohitlko.swasthly.data.gym

import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.withUsualTarget
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY

/** A week the user can start from. */
enum class ReadyPlan(val days: Map<DayOfWeek, String>) {
    FullBody(mapOf(MONDAY to "full_body_a", WEDNESDAY to "full_body_b", FRIDAY to "full_body_c")),
    UpperLower(mapOf(MONDAY to "upper_a", TUESDAY to "lower_a", THURSDAY to "upper_b", FRIDAY to "lower_b")),
    PushPullLegs(
        mapOf(
            MONDAY to "push", TUESDAY to "pull", WEDNESDAY to "legs",
            THURSDAY to "push", FRIDAY to "pull", SATURDAY to "legs",
        ),
    ),
    ;

    val workoutIds: Map<DayOfWeek, String> get() = days.mapValues { (_, id) -> READY_PREFIX + id }
}

/** Always the same ids, so choosing a plan twice keeps the user's changes instead of adding copies. */
private const val READY_PREFIX = "ready_"

private class Ready(
    val id: String,
    val name: String,
    /** RepDB exercise ids and a number of sets. */
    vararg val exercises: Pair<String, Int>,
)

private val READY = listOf(
    Ready("chest_biceps", "Chest and biceps",
        "bench-press" to 4, "incline-db-press" to 3, "cable-fly" to 3,
        "push-up" to 2, "barbell-curl" to 3, "hammer-curl" to 3,
    ),
    Ready("back_triceps", "Back and triceps",
        "lat-pulldown" to 4, "barbell-row" to 3, "seated-cable-row" to 3,
        "face-pull" to 3, "tricep-pushdown" to 3, "skull-crusher" to 3,
    ),
    Ready("shoulders_core", "Shoulders and core",
        "dumbbell-shoulder-press" to 4, "lateral-raise" to 3, "rear-delt-fly" to 3,
        "crunches" to 3, "plank" to 3,
    ),
    Ready("cardio_core", "Cardio and core",
        "treadmill-running" to 1, "crunches" to 3, "side-plank" to 3,
        "plank" to 3,
    ),
    Ready("full_body_a", "Full body A",
        "squat" to 3, "bench-press" to 3, "barbell-row" to 3,
        "lateral-raise" to 3, "plank" to 3,
    ),
    Ready("full_body_b", "Full body B",
        "romanian-deadlift" to 3, "dumbbell-shoulder-press" to 3, "lat-pulldown" to 3,
        "lunge" to 3, "crunches" to 3,
    ),
    Ready("full_body_c", "Full body C",
        "leg-press" to 3, "incline-db-press" to 3, "seated-cable-row" to 3,
        "hip-thrust" to 3, "side-plank" to 3,
    ),
    Ready("upper_a", "Upper body A",
        "bench-press" to 4, "barbell-row" to 4, "dumbbell-shoulder-press" to 3,
        "lat-pulldown" to 3, "bicep-curl" to 3, "tricep-pushdown" to 3,
    ),
    Ready("lower_a", "Lower body A",
        "squat" to 4, "romanian-deadlift" to 3, "leg-press" to 3,
        "leg-curl" to 3, "standing-calf-raise" to 3, "plank" to 3,
    ),
    Ready("upper_b", "Upper body B",
        "incline-db-press" to 4, "seated-cable-row" to 4, "lateral-raise" to 3,
        "face-pull" to 3, "hammer-curl" to 3, "overhead-tricep-extension" to 3,
    ),
    Ready("lower_b", "Lower body B",
        "leg-press" to 4, "hip-thrust" to 3, "lunge" to 3,
        "leg-extension" to 3, "seated-calf-raise" to 3, "crunches" to 3,
    ),
    Ready("push", "Push",
        "bench-press" to 4, "dumbbell-shoulder-press" to 3, "incline-db-press" to 3,
        "lateral-raise" to 3, "tricep-pushdown" to 3, "overhead-tricep-extension" to 3,
    ),
    Ready("pull", "Pull",
        "lat-pulldown" to 4, "barbell-row" to 3, "seated-cable-row" to 3,
        "face-pull" to 3, "barbell-curl" to 3, "hammer-curl" to 3,
    ),
    Ready("legs", "Legs",
        "squat" to 4, "romanian-deadlift" to 3, "leg-press" to 3,
        "leg-curl" to 3, "standing-calf-raise" to 4, "plank" to 3,
    ),
)

/** Keys of the classic exercises, which people usually look for. */
internal val WELL_KNOWN: Set<String> =
    READY.flatMap { ready -> ready.exercises.map { (id, _) -> BUILT_IN_PREFIX + id } }.toSet()

/** The ready-made workouts. An exercise that left the library is skipped. */
fun readyWorkouts(library: List<Exercise>, createdAtMillis: Long): List<Workout> {
    val byKey = library.associateBy { it.key }
    return READY.mapIndexed { index, ready ->
        Workout(
            id = READY_PREFIX + ready.id,
            name = ready.name,
            exercises = ready.exercises.mapNotNull { (id, sets) ->
                byKey[BUILT_IN_PREFIX + id]?.withUsualTarget()?.copy(sets = sets)
            },
            createdAtMillis = createdAtMillis + index,
        )
    }.filter { it.exercises.isNotEmpty() }
}
