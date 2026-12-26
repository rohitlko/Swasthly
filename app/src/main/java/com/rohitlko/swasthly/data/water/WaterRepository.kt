package com.rohitlko.swasthly.data.water

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The security rules use the same limit. */
const val MAX_WATER_PER_DAY_ML = 10_000

interface WaterRepository {
    /** The total for that day in ml, or null if it couldn't be loaded. */
    fun observeTotal(userId: String, day: LocalDate): Flow<Int?>

    /** In ml, only for days with a drink. Null if they couldn't be loaded. */
    fun observeTotals(userId: String, from: LocalDate, to: LocalDate): Flow<Map<LocalDate, Int>?>

    /** The user's own goal in ml, or null to use the suggested one. */
    fun observeGoal(userId: String): Flow<Int?>

    /** Adds to the day's total. A negative amount undoes a drink. Returns false if refused. */
    suspend fun add(userId: String, day: LocalDate, ml: Int): Boolean

    /** Null goes back to the suggested goal. Returns false if refused. */
    suspend fun setGoal(userId: String, ml: Int?): Boolean
}
