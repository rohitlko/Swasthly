package com.rohitlko.swasthly.data.habits

import android.util.Log
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import javax.inject.Inject

class FirestoreHabitsRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val clock: Clock,
) : HabitsRepository {

    private fun habits(userId: String) =
        firestore.collection("users").document(userId).collection("habits")

    override fun observe(userId: String): Flow<List<Habit>?> = callbackFlow {
        val registration = habits(userId).orderBy("createdAtMillis").addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("HabitsRepository", "Couldn't load: ${error.code}")
            trySend(snapshot?.documents?.mapNotNull { it.data?.toHabit(it.id) })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun add(userId: String, details: HabitDetails): Boolean =
        habits(userId).document().set(
            details.toFields().filterValues { it != null } + mapOf(
                "doneDates" to emptyList<String>(),
                // The phone's time, so new habits stay in order while offline.
                "createdAtMillis" to clock.millis(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).savedOrQueued()

    override suspend fun edit(userId: String, habitId: String, details: HabitDetails): Boolean =
        habits(userId).document(habitId)
            .update(details.toFields().mapValues { it.value ?: FieldValue.delete() } + updatedNow())
            .savedOrQueued()

    override suspend fun setDone(
        userId: String,
        habitId: String,
        day: LocalDate,
        isDone: Boolean,
    ): Boolean {
        // Adds or removes just this date, so ticks from two phones are combined.
        return habits(userId).document(habitId)
            .update(mapOf("doneDates" to doneChange(day, isDone)) + updatedNow())
            .savedOrQueued()
    }

    override suspend fun setAmount(
        userId: String,
        habitId: String,
        day: LocalDate,
        amount: Int,
        isDone: Boolean,
    ): Boolean = habits(userId).document(habitId)
        .update(
            FieldPath.of("amounts", day.toString()), if (amount > 0) amount else FieldValue.delete(),
            "doneDates", doneChange(day, isDone),
            "updatedAt", FieldValue.serverTimestamp(),
        )
        .savedOrQueued()

    private fun doneChange(day: LocalDate, isDone: Boolean): FieldValue =
        if (isDone) FieldValue.arrayUnion(day.toString()) else FieldValue.arrayRemove(day.toString())

    private fun updatedNow() = mapOf("updatedAt" to FieldValue.serverTimestamp())

    override suspend fun delete(userId: String, habitId: String): Boolean =
        habits(userId).document(habitId).delete().savedOrQueued()

}

/** Null means that the field isn't saved. */
internal fun HabitDetails.toFields(): Map<String, Any?> = mapOf(
    "name" to name,
    "weekdays" to weekdays.toNumbers(),
    "description" to description.ifEmpty { null },
    "icon" to icon.name,
    "color" to color.name,
    "type" to type.name,
    "target" to target,
    "unit" to unit.takeIf { it.isNotEmpty() && target != null },
)

/** Monday is 1 and Sunday is 7. */
private fun Set<DayOfWeek>.toNumbers(): List<Int> = map { it.value }.sorted()

/**
 * Returns null if the name or days are missing. Unreadable dates are skipped.
 * Habits from before there were types, icons and targets get the usual ones.
 */
internal fun Map<String, Any?>.toHabit(id: String): Habit? {
    val weekdays = (this["weekdays"] as? List<*>).orEmpty()
        .mapNotNull { (it as? Number)?.toInt() }
        .filter { it in 1..7 }
        .map(DayOfWeek::of)
        .toSet()
    return Habit(
        id = id,
        details = HabitDetails(
            name = this["name"] as? String ?: return null,
            weekdays = weekdays.ifEmpty { return null },
            description = this["description"] as? String ?: "",
            icon = HabitIcon.entries.find { it.name == this["icon"] } ?: HabitIcon.Check,
            color = HabitColor.entries.find { it.name == this["color"] } ?: HabitColor.Teal,
            type = HabitType.entries.find { it.name == this["type"] } ?: HabitType.Build,
            target = (this["target"] as? Number)?.toInt()?.takeIf { it in HABIT_TARGET_RANGE },
            unit = this["unit"] as? String ?: "",
        ),
        doneDates = (this["doneDates"] as? List<*>).orEmpty().mapNotNull(::toDate).toSet(),
        createdOn = (this["createdAtMillis"] as? Number)
            ?.let { Instant.ofEpochMilli(it.toLong()).atZone(ZoneId.systemDefault()).toLocalDate() },
        amounts = (this["amounts"] as? Map<*, *>).orEmpty().entries.mapNotNull { (day, amount) ->
            (toDate(day) ?: return@mapNotNull null) to ((amount as? Number)?.toInt() ?: return@mapNotNull null)
        }.toMap(),
    )
}

private fun toDate(value: Any?): LocalDate? =
    try {
        (value as? String)?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }
