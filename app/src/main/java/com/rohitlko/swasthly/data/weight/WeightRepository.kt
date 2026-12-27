package com.rohitlko.swasthly.data.weight

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rohitlko.swasthly.data.savedOrQueued
import com.rohitlko.swasthly.domain.WeightEnds
import com.rohitlko.swasthly.domain.WeightEntry
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject

/** Functions that change something return false if the server refused. */
interface WeightRepository {
    /** The latest weigh-ins, newest first. Null if they couldn't be loaded. */
    fun observeRecent(userId: String): Flow<List<WeightEntry>?>

    /** Reads only these two. Null without any weigh-in, or if they couldn't be loaded. */
    fun observeEnds(userId: String): Flow<WeightEnds?>

    /** Both days included, oldest first. Null if they couldn't be loaded. */
    fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<WeightEntry>?>

    /** One per day: saving again replaces it. [updatesProfile] also makes it the profile's weight. */
    suspend fun save(userId: String, entry: WeightEntry, updatesProfile: Boolean): Boolean

    suspend fun delete(userId: String, day: LocalDate): Boolean
}

private const val RECENT_COUNT = 30L

class FirestoreWeightRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : WeightRepository {

    private fun user(userId: String) = firestore.collection("users").document(userId)
    private fun weights(userId: String) = user(userId).collection("weights")

    override fun observeRecent(userId: String): Flow<List<WeightEntry>?> =
        weights(userId).orderBy("day", Query.Direction.DESCENDING).limit(RECENT_COUNT).observe()

    override fun observeEnds(userId: String): Flow<WeightEnds?> {
        val byDay = { direction: Query.Direction -> weights(userId).orderBy("day", direction).limit(1).observe() }
        return combine(byDay(Query.Direction.ASCENDING), byDay(Query.Direction.DESCENDING)) { first, latest ->
            WeightEnds(first?.firstOrNull() ?: return@combine null, latest?.firstOrNull() ?: return@combine null)
        }
    }

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<WeightEntry>?> =
        weights(userId)
            .whereGreaterThanOrEqualTo("day", from.toString())
            .whereLessThanOrEqualTo("day", to.toString())
            .orderBy("day")
            .observe()

    private fun Query.observe(): Flow<List<WeightEntry>?> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("WeightRepository", "Couldn't load: ${error.code}")
            trySend(snapshot?.documents?.mapNotNull { it.data?.toWeightEntry() })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun save(userId: String, entry: WeightEntry, updatesProfile: Boolean): Boolean {
        val time = "updatedAt" to FieldValue.serverTimestamp()
        val batch = firestore.batch()
        batch.set(weights(userId).document(entry.day.toString()), entry.toFields() + time)
        if (updatesProfile) batch.update(user(userId), mapOf("weightKg" to entry.weightKg, time))
        return batch.commit().savedOrQueued()
    }

    override suspend fun delete(userId: String, day: LocalDate): Boolean =
        weights(userId).document(day.toString()).delete().savedOrQueued()
}

internal fun WeightEntry.toFields(): Map<String, Any> = mapOf("day" to day.toString(), "weightKg" to weightKg)

/** Returns null if something is missing or unreadable. */
internal fun Map<String, Any?>.toWeightEntry(): WeightEntry? {
    val day = try {
        LocalDate.parse(this["day"] as? String ?: return null)
    } catch (_: DateTimeParseException) {
        return null
    }
    return WeightEntry(day, (this["weightKg"] as? Number)?.toDouble() ?: return null)
}
