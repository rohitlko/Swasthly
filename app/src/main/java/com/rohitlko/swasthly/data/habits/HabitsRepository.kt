package com.rohitlko.swasthly.data.habits

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate

/** The security rules use the same limit. */
const val MAX_HABIT_NAME_LENGTH = 60

data class Habit(
    val id: String,
    val name: String,
    val weekdays: Set<DayOfWeek>,
    val doneDates: Set<LocalDate>,
    val createdOn: LocalDate? = null,
)

/** Every function that changes something returns false if the server refused. */
interface HabitsRepository {
    /** Oldest habit first, or null if they couldn't be loaded. */
    fun observe(userId: String): Flow<List<Habit>?>

    suspend fun add(userId: String, name: String, weekdays: Set<DayOfWeek>): Boolean

    suspend fun edit(userId: String, habitId: String, name: String, weekdays: Set<DayOfWeek>): Boolean

    suspend fun setDone(userId: String, habitId: String, day: LocalDate, isDone: Boolean): Boolean

    suspend fun delete(userId: String, habitId: String): Boolean
}
