package com.rohitlko.swasthly.data.habits

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate

class FakeHabitsRepository : HabitsRepository {
    val habits = MutableStateFlow(emptyMap<String, List<Habit>>())
    var acceptsSaves = true

    fun of(userId: String) = habits.value[userId].orEmpty()

    override fun observe(userId: String): Flow<List<Habit>?> = habits.map { it[userId].orEmpty() }

    private fun change(userId: String, action: (List<Habit>) -> List<Habit>): Boolean {
        if (acceptsSaves) habits.value += userId to action(of(userId))
        return acceptsSaves
    }

    override suspend fun add(userId: String, name: String, weekdays: Set<DayOfWeek>) =
        change(userId) { it + Habit("h${it.size + 1}", name, weekdays, emptySet()) }

    override suspend fun edit(userId: String, habitId: String, name: String, weekdays: Set<DayOfWeek>) =
        change(userId) { all ->
            all.map { if (it.id == habitId) it.copy(name = name, weekdays = weekdays) else it }
        }

    override suspend fun setDone(userId: String, habitId: String, day: LocalDate, isDone: Boolean) =
        change(userId) { all ->
            all.map {
                when {
                    it.id != habitId -> it
                    isDone -> it.copy(doneDates = it.doneDates + day)
                    else -> it.copy(doneDates = it.doneDates - day)
                }
            }
        }

    override suspend fun delete(userId: String, habitId: String) =
        change(userId) { all -> all.filter { it.id != habitId } }
}
