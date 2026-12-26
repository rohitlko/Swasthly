package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

/** The security rules use the same limit. */
const val MAX_FOOD_GRAMS = 3_000.0

// The "key" is what gets stored in Firestore. Never change one after launch.
enum class Meal(val key: String) {
    Breakfast("breakfast"),
    Lunch("lunch"),
    Dinner("dinner"),
    Snack("snack"),
    ;

    companion object {
        fun suggestedAt(time: LocalTime): Meal = when (time.hour) {
            in 4..10 -> Breakfast
            in 11..15 -> Lunch
            in 18..22 -> Dinner
            else -> Snack
        }
    }
}

data class FoodEntry(
    /** Can be empty for a new entry, which then gets one when it's saved. */
    val id: String,
    val day: LocalDate,
    val meal: Meal,
    val foodKey: String,
    val name: String,
    /** Null when the quantity is in grams. */
    val portion: String?,
    val quantity: Double,
    /** Null if the weight isn't known, which only happens for the user's own dishes. */
    val grams: Double?,
    /** For the whole amount eaten. Stored, so old days never change if the food list does. */
    val nutrients: Nutrients,
    val createdAtMillis: Long,
)

/** Functions that change something return false if the server refused. */
interface FoodLogRepository {
    /** Oldest entry first, or null if they couldn't be loaded. */
    fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?>

    /** Both days included, in no special order. Null if they couldn't be loaded. */
    fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<FoodEntry>?>

    /** The latest entries from any day, newest first. */
    suspend fun recent(userId: String): List<FoodEntry>

    /** Adds the entry, or replaces the one with the same id. */
    suspend fun save(userId: String, entry: FoodEntry): Boolean

    /** Adds new entries together: either all of them are saved or none. */
    suspend fun addAll(userId: String, entries: List<FoodEntry>): Boolean

    suspend fun delete(userId: String, entryId: String): Boolean
}
