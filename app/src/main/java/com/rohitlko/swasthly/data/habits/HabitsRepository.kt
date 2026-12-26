package com.rohitlko.swasthly.data.habits

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate

data class Habit(
    val id: String,
    val details: HabitDetails,
    /** Saved on its own, so another target later doesn't change the days before it. */
    val doneDates: Set<LocalDate>,
    val createdOn: LocalDate? = null,
    val amounts: Map<LocalDate, Int> = emptyMap(),
) {
    /** A habit that is just ticked. */
    constructor(id: String, name: String, weekdays: Set<DayOfWeek>, doneDates: Set<LocalDate>, createdOn: LocalDate? = null) :
        this(id, HabitDetails(name, weekdays), doneDates, createdOn)

    val name: String get() = details.name
    val weekdays: Set<DayOfWeek> get() = details.weekdays

    /** A day ticked before the habit had a target counts as reached. */
    fun amountOn(day: LocalDate): Int = amounts[day] ?: if (day in doneDates) details.target ?: 0 else 0
}

/** Every function that changes something returns false if the server refused. */
interface HabitsRepository {
    /** Oldest habit first, or null if they couldn't be loaded. */
    fun observe(userId: String): Flow<List<Habit>?>

    suspend fun add(userId: String, details: HabitDetails): Boolean

    suspend fun edit(userId: String, habitId: String, details: HabitDetails): Boolean

    suspend fun setDone(userId: String, habitId: String, day: LocalDate, isDone: Boolean): Boolean

    /** Saves the day's amount, together with whether the target was reached. */
    suspend fun setAmount(userId: String, habitId: String, day: LocalDate, amount: Int, isDone: Boolean): Boolean

    suspend fun delete(userId: String, habitId: String): Boolean
}
