package com.rohitlko.swasthly.data.food

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.rohitlko.swasthly.data.savedOrQueued
import com.rohitlko.swasthly.domain.Nutrient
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

    override fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?> =
        log(userId).whereEqualTo("day", day.toString()).observe()

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<FoodEntry>?> =
        log(userId)
            .whereGreaterThanOrEqualTo("day", from.toString())
            .whereLessThanOrEqualTo("day", to.toString())
            .observe()

    private fun Query.observe(): Flow<List<FoodEntry>?> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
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

    private fun document(userId: String, entry: FoodEntry) =
        if (entry.id.isEmpty()) log(userId).document() else log(userId).document(entry.id)

    override suspend fun save(userId: String, entry: FoodEntry): Boolean {
        return document(userId, entry).set(entry.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()
    }

    override suspend fun addAll(userId: String, entries: List<FoodEntry>): Boolean {
        val batch = firestore.batch()
        entries.forEach { entry ->
            batch.set(
                document(userId, entry),
                entry.toFields() + ("updatedAt" to FieldValue.serverTimestamp()),
            )
        }
        return batch.commit().savedOrQueued()
    }

    override suspend fun delete(userId: String, entryId: String): Boolean =
        log(userId).document(entryId).delete().savedOrQueued()
}

internal fun FoodEntry.toFields(): Map<String, Any> = toAmount().toFields() + mapOf(
    "day" to day.toString(),
    "meal" to meal.key,
    "createdAtMillis" to createdAtMillis,
)

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toFoodEntry(id: String): FoodEntry? {
    val day = try {
        LocalDate.parse(this["day"] as? String ?: return null)
    } catch (_: DateTimeParseException) {
        return null
    }
    return toFoodAmount()?.toEntry(
        id = id,
        day = day,
        meal = Meal.entries.find { it.key == this["meal"] } ?: return null,
        createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: return null,
    )
}

internal fun FoodAmount.toFields(): Map<String, Any> = buildMap {
    put("foodKey", foodKey)
    put("name", name)
    portion?.let { put("portion", it) }
    put("quantity", quantity)
    grams?.let { put("grams", it) }
    putAll(nutrients.toFields())
}

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toFoodAmount(): FoodAmount? {
    val portion = this["portion"] as? String
    val grams = number("grams")
    if (grams == null && portion == null || grams != null && grams <= 0) return null
    return FoodAmount(
        foodKey = this["foodKey"] as? String ?: return null,
        name = this["name"] as? String ?: return null,
        portion = portion,
        quantity = number("quantity")?.takeIf { it > 0 } ?: return null,
        grams = grams,
        nutrients = toNutrients() ?: return null,
    )
}

internal fun Nutrients.toFields(): Map<String, Any> = buildMap {
    put("calories", calories)
    put("protein", protein)
    put("carbs", carbs)
    put("fat", fat)
    if (more.isNotEmpty()) put("more", more.mapKeys { it.key.key })
}

internal fun Map<String, Any?>.toNutrients(): Nutrients? = Nutrients(
    calories = number("calories") ?: return null,
    protein = number("protein") ?: return null,
    carbs = number("carbs") ?: return null,
    fat = number("fat") ?: return null,
    more = buildMap {
        val saved = this@toNutrients["more"] as? Map<*, *> ?: return@buildMap
        Nutrient.entries.forEach { nutrient ->
            (saved[nutrient.key] as? Number)?.toDouble()?.takeIf { it >= 0 && it.isFinite() }?.let { put(nutrient, it) }
        }
    },
)

internal fun Map<String, Any?>.number(key: String): Double? = (this[key] as? Number)?.toDouble()
