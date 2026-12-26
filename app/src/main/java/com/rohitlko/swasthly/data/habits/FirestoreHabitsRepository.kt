package com.rohitlko.swasthly.data.habits

import android.util.Log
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

    override suspend fun add(userId: String, name: String, weekdays: Set<DayOfWeek>): Boolean =
        habits(userId).document().set(
            mapOf(
                "name" to name,
                "weekdays" to weekdays.toNumbers(),
                "doneDates" to emptyList<String>(),
                // The phone's time, so new habits stay in order while offline.
                "createdAtMillis" to clock.millis(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).savedOrQueued()

    override suspend fun edit(
        userId: String,
        habitId: String,
        name: String,
        weekdays: Set<DayOfWeek>,
    ): Boolean = update(userId, habitId, "name" to name, "weekdays" to weekdays.toNumbers())

    override suspend fun setDone(
        userId: String,
        habitId: String,
        day: LocalDate,
        isDone: Boolean,
    ): Boolean {
        // Adds or removes just this date, so ticks from two phones are combined.
        val date = day.toString()
        val change = if (isDone) FieldValue.arrayUnion(date) else FieldValue.arrayRemove(date)
        return update(userId, habitId, "doneDates" to change)
    }

    override suspend fun delete(userId: String, habitId: String): Boolean =
        habits(userId).document(habitId).delete().savedOrQueued()

    private suspend fun update(userId: String, habitId: String, vararg changes: Pair<String, Any>) =
        habits(userId).document(habitId)
            .update(mapOf(*changes, "updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()
}

/** Monday is 1 and Sunday is 7. */
private fun Set<DayOfWeek>.toNumbers(): List<Int> = map { it.value }.sorted()

/** Returns null if the name or days are missing. Unreadable dates are skipped. */
internal fun Map<String, Any?>.toHabit(id: String): Habit? {
    val weekdays = (this["weekdays"] as? List<*>).orEmpty()
        .mapNotNull { (it as? Number)?.toInt() }
        .filter { it in 1..7 }
        .map(DayOfWeek::of)
        .toSet()
    return Habit(
        id = id,
        name = this["name"] as? String ?: return null,
        weekdays = weekdays.ifEmpty { return null },
        doneDates = (this["doneDates"] as? List<*>).orEmpty().mapNotNull(::toDate).toSet(),
        createdOn = (this["createdAtMillis"] as? Number)
            ?.let { Instant.ofEpochMilli(it.toLong()).atZone(ZoneId.systemDefault()).toLocalDate() },
    )
}

private fun toDate(value: Any?): LocalDate? =
    try {
        (value as? String)?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }
