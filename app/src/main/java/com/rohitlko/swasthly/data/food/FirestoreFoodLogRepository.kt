package com.rohitlko.swasthly.data.food

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.rohitlko.swasthly.data.savedOrQueued
import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject

private const val TAG = "FoodLogRepository"
private const val RECENT_ENTRIES = 50L

class FirestoreFoodLogRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : FoodLogRepository {

    private fun log(userId: String) =
        firestore.collection("users").document(userId).collection("foodLog")

    override fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?> = callbackFlow {
        val registration = log(userId).whereEqualTo("day", day.toString())
            .addSnapshotListener { snapshot, error ->
                if (error != null) Log.w(TAG, "Couldn't load: ${error.code}")
                trySend(
                    snapshot?.documents
                        ?.mapNotNull { it.data?.toFoodEntry(it.id) }
                        ?.sortedBy { it.createdAtMillis },
                )
            }
        awaitClose { registration.remove() }
    }

    override suspend fun recent(userId: String): List<FoodEntry> =
        try {
            log(userId).orderBy("createdAtMillis", Query.Direction.DESCENDING).limit(RECENT_ENTRIES)
                .get().await().documents.mapNotNull { it.data?.toFoodEntry(it.id) }
        } catch (e: FirebaseFirestoreException) {
            // Only a shortcut, so searching still works without it.
            Log.w(TAG, "Couldn't load recent foods: ${e.code}")
            emptyList()
        }

    override suspend fun save(userId: String, entry: FoodEntry): Boolean {
        val document = if (entry.id.isEmpty()) log(userId).document() else log(userId).document(entry.id)
        return document.set(entry.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()
    }

    override suspend fun delete(userId: String, entryId: String): Boolean =
        log(userId).document(entryId).delete().savedOrQueued()
}

internal fun FoodEntry.toFields(): Map<String, Any> = buildMap {
    put("day", day.toString())
    put("meal", meal.key)
    put("foodKey", foodKey)
    put("name", name)
    portion?.let { put("portion", it) }
    put("quantity", quantity)
    put("grams", grams)
    put("calories", nutrients.calories)
    put("protein", nutrients.protein)
    put("carbs", nutrients.carbs)
    put("fat", nutrients.fat)
    put("createdAtMillis", createdAtMillis)
}

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toFoodEntry(id: String): FoodEntry? {
    fun number(key: String) = (this[key] as? Number)?.toDouble()
    return FoodEntry(
        id = id,
        day = try {
            LocalDate.parse(this["day"] as? String ?: return null)
        } catch (_: DateTimeParseException) {
            return null
        },
        meal = Meal.entries.find { it.key == this["meal"] } ?: return null,
        foodKey = this["foodKey"] as? String ?: return null,
        name = this["name"] as? String ?: return null,
        portion = this["portion"] as? String,
        quantity = number("quantity") ?: return null,
        grams = number("grams")?.takeIf { it > 0 } ?: return null,
        nutrients = Nutrients(
            calories = number("calories") ?: return null,
            protein = number("protein") ?: return null,
            carbs = number("carbs") ?: return null,
            fat = number("fat") ?: return null,
        ),
        createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: return null,
    )
}
