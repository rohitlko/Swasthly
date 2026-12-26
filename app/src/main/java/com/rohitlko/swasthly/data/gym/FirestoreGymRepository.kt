package com.rohitlko.swasthly.data.gym

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rohitlko.swasthly.data.savedOrQueued
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject

private const val TAG = "GymRepository"
internal const val OWN_PREFIX = "own:"

class FirestoreGymRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : GymRepository {

    private fun user(userId: String) = firestore.collection("users").document(userId)
    private fun workouts(userId: String) = user(userId).collection("workouts")
    private fun schedule(userId: String) = user(userId).collection("settings").document("gym")
    private fun days(userId: String) = user(userId).collection("gymDays")
    private fun ownExercises(userId: String) = user(userId).collection("exercises")

    override fun observeWorkouts(userId: String) =
        workouts(userId).orderBy("createdAtMillis").observe { it.data?.toWorkout(it.id) }

    override suspend fun saveWorkouts(userId: String, workouts: List<Workout>): Boolean {
        val batch = firestore.batch()
        workouts.forEach { workout ->
            val document = workouts(userId).run { if (workout.id.isEmpty()) document() else document(workout.id) }
            batch.set(document, workout.toFields().withTime())
        }
        return batch.commit().savedOrQueued()
    }

    override suspend fun deleteWorkout(userId: String, workoutId: String): Boolean =
        workouts(userId).document(workoutId).delete().savedOrQueued()

    override fun observeSchedule(userId: String): Flow<List<WeekPlan>?> = callbackFlow {
        val registration = schedule(userId).addSnapshotListener { snapshot, error ->
            if (error != null) Log.w(TAG, "Couldn't load the schedule: ${error.code}")
            trySend(snapshot?.let { it.data?.toSchedule().orEmpty() })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun saveSchedule(userId: String, schedule: List<WeekPlan>): Boolean =
        schedule(userId).set(schedule.toFields().withTime()).savedOrQueued()

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate) =
        days(userId)
            .whereGreaterThanOrEqualTo("day", from.toString())
            .whereLessThanOrEqualTo("day", to.toString())
            .observe { it.data?.toSavedDay() }

    override fun observeRecentDays(userId: String, until: LocalDate) =
        days(userId)
            .whereLessThanOrEqualTo("day", until.toString())
            .orderBy("day", Query.Direction.DESCENDING)
            .limit(HISTORY_DAYS.toLong())
            .observe { it.data?.toSavedDay() }

    override suspend fun saveDay(userId: String, day: SavedDay): Boolean =
        days(userId).document(day.date.toString()).set(day.toFields().withTime()).savedOrQueued()

    override suspend fun deleteDay(userId: String, date: LocalDate): Boolean =
        days(userId).document(date.toString()).delete().savedOrQueued()

    override fun observeOwnExercises(userId: String) =
        ownExercises(userId).orderBy("createdAtMillis").observe { it.data?.toOwnExercise(it.id) }

    override suspend fun saveOwnExercise(userId: String, exercise: Exercise, createdAtMillis: Long): Boolean {
        val id = exercise.key.removePrefix(OWN_PREFIX)
        val document = ownExercises(userId).run { if (id.isEmpty()) document() else document(id) }
        val fields = mutableMapOf<String, Any>(
            "name" to exercise.name,
            "bodyPart" to exercise.bodyPart.key,
            "isTimed" to exercise.isTimed,
        )
        // The date it was added never changes.
        if (id.isEmpty()) return document.set((fields + ("createdAtMillis" to createdAtMillis)).withTime()).savedOrQueued()
        return document.update(fields.withTime()).savedOrQueued()
    }

    override suspend fun deleteOwnExercise(userId: String, key: String): Boolean =
        ownExercises(userId).document(key.removePrefix(OWN_PREFIX)).delete().savedOrQueued()

    private fun Map<String, Any>.withTime() = this + ("updatedAt" to FieldValue.serverTimestamp())

    private fun <T : Any> Query.observe(read: (DocumentSnapshot) -> T?): Flow<List<T>?> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) Log.w(TAG, "Couldn't load: ${error.code}")
            trySend(snapshot?.documents?.mapNotNull(read))
        }
        awaitClose { registration.remove() }
    }
}

internal fun Workout.toFields(): Map<String, Any> = mapOf(
    "name" to name,
    "exercises" to exercises.map { it.toFields() },
    "createdAtMillis" to createdAtMillis,
)

/** Returns null if something required is missing. Unreadable exercises are skipped. */
internal fun Map<String, Any?>.toWorkout(id: String): Workout? = Workout(
    id = id,
    name = this["name"] as? String ?: return null,
    exercises = maps("exercises").mapNotNull { it.toPlannedExercise() },
    createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: return null,
)

internal fun SavedDay.toFields(): Map<String, Any> = buildMap {
    put("day", date.toString())
    workoutId?.let { put("workoutId", it) }
    put("name", name)
    put("exercises", exercises.map { it.toFields() })
    minutes?.let { put("minutes", it) }
    calories?.let { put("calories", it) }
}

private fun DayExercise.toFields(): Map<String, Any> = buildMap {
    putAll(exercise.toFields())
    put("isDone", isDone)
    if (sets.isNotEmpty()) put("logged", sets.map { it.toFields() })
}

private fun LoggedSet.toFields(): Map<String, Any> = buildMap {
    reps?.let { put("reps", it) }
    seconds?.let { put("seconds", it) }
    weightKg?.let { put("weightKg", it) }
    atMillis?.let { put("atMillis", it) }
}

private fun Map<String, Any?>.toLoggedSet(): LoggedSet? = LoggedSet(
    reps = (this["reps"] as? Number)?.toInt(),
    seconds = (this["seconds"] as? Number)?.toInt(),
    weightKg = (this["weightKg"] as? Number)?.toDouble(),
    atMillis = (this["atMillis"] as? Number)?.toLong(),
).takeIf { it.reps != null || it.seconds != null }

/** Returns null if the date is missing. Unreadable exercises are skipped. */
internal fun Map<String, Any?>.toSavedDay(): SavedDay? = SavedDay(
    date = toDate(this["day"]) ?: return null,
    workoutId = this["workoutId"] as? String,
    name = this["name"] as? String ?: "",
    exercises = maps("exercises").mapNotNull { fields ->
        fields.toPlannedExercise()?.let { DayExercise(it, fields["isDone"] == true, fields.maps("logged").mapNotNull { set -> set.toLoggedSet() }) }
    },
    minutes = (this["minutes"] as? Number)?.toInt(),
    calories = (this["calories"] as? Number)?.toInt(),
)

private fun PlannedExercise.toFields(): Map<String, Any> = buildMap {
    put("exercise", exerciseKey)
    put("name", name)
    put("bodyPart", bodyPart.key)
    put("sets", sets)
    reps?.let {
        put("repsFrom", it.first)
        put("repsTo", it.last)
    }
    seconds?.let { put("seconds", it) }
    weightKg?.let { put("weightKg", it) }
    restSeconds?.let { put("restSeconds", it) }
}

private fun Map<String, Any?>.toPlannedExercise(): PlannedExercise? {
    fun int(key: String) = (this[key] as? Number)?.toInt()
    val repsFrom = int("repsFrom")
    val repsTo = int("repsTo")
    val reps = if (repsFrom != null && repsTo != null) repsFrom..repsTo else null
    val seconds = int("seconds")
    if (reps == null && seconds == null) return null
    return PlannedExercise(
        exerciseKey = this["exercise"] as? String ?: return null,
        name = this["name"] as? String ?: return null,
        bodyPart = toBodyPart(this["bodyPart"]) ?: return null,
        sets = int("sets") ?: return null,
        reps = reps,
        seconds = seconds,
        weightKg = (this["weightKg"] as? Number)?.toDouble(),
        restSeconds = int("restSeconds"),
    )
}

/** Weekdays: 1 is Monday, 7 is Sunday. */
internal fun List<WeekPlan>.toFields(): Map<String, Any> = mapOf(
    "plans" to map { plan ->
        mapOf(
            "from" to plan.from.toString(),
            "days" to plan.workoutIds.mapKeys { (day, _) -> day.value.toString() },
        )
    },
)

internal fun Map<String, Any?>.toSchedule(): List<WeekPlan> = maps("plans").mapNotNull { plan ->
    val days = (plan["days"] as? Map<*, *>).orEmpty().entries.mapNotNull { (day, workoutId) ->
        val number = (day as? String)?.toIntOrNull()?.takeIf { it in 1..7 } ?: return@mapNotNull null
        (workoutId as? String)?.let { DayOfWeek.of(number) to it }
    }
    toDate(plan["from"])?.let { WeekPlan(it, days.toMap()) }
}

internal fun Map<String, Any?>.toOwnExercise(id: String): Exercise? = Exercise(
    key = OWN_PREFIX + id,
    name = this["name"] as? String ?: return null,
    bodyPart = toBodyPart(this["bodyPart"]) ?: return null,
    isTimed = this["isTimed"] == true,
)

private fun Map<String, Any?>.maps(key: String): List<Map<String, Any?>> {
    @Suppress("UNCHECKED_CAST") // Firestore's maps always have text keys.
    return (this[key] as? List<*>).orEmpty().mapNotNull { it as? Map<String, Any?> }
}

private fun toBodyPart(value: Any?) = BodyPart.entries.find { it.key == value }

private fun toDate(value: Any?): LocalDate? =
    try {
        (value as? String)?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }
