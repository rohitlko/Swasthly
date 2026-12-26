package com.rohitlko.swasthly.data.water

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class FakeWaterRepository : WaterRepository {
    /** Keys look like "user 2026-12-25". */
    val totals = MutableStateFlow(emptyMap<String, Int>())
    val goals = MutableStateFlow(emptyMap<String, Int?>())
    var acceptsSaves = true

    override fun observeTotal(userId: String, day: LocalDate): Flow<Int?> =
        totals.map { it["$userId $day"] ?: 0 }

    override fun observeTotals(userId: String, from: LocalDate, to: LocalDate) = totals.map { all ->
        all.filterKeys { it.startsWith("$userId ") }
            .mapKeys { LocalDate.parse(it.key.removePrefix("$userId ")) }
            .filterKeys { it in from..to }
    }

    override fun observeGoal(userId: String): Flow<Int?> = goals.map { it[userId] }

    override suspend fun add(userId: String, day: LocalDate, ml: Int): Boolean {
        if (!acceptsSaves) return false
        val key = "$userId $day"
        totals.value += key to (totals.value[key] ?: 0) + ml
        return true
    }

    override suspend fun setGoal(userId: String, ml: Int?): Boolean {
        if (acceptsSaves) goals.value += userId to ml
        return acceptsSaves
    }
}
