package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.weight.toFields
import com.rohitlko.swasthly.data.weight.toWeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeightTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val losing = testProfile.copy(goal = Goal.Lose, weightKg = 70.0, targetWeightKg = 62.0, weeklyPaceKg = 0.5)

    @Test
    fun `knows when the target is reached`() {
        assertFalse(losing.hasReachedTarget(62.1))
        assertTrue(losing.hasReachedTarget(62.0))
        val gaining = losing.copy(goal = Goal.Gain, targetWeightKg = 75.0)
        assertFalse(gaining.hasReachedTarget(74.9))
        assertTrue(gaining.hasReachedTarget(75.0))
        assertFalse(losing.copy(goal = Goal.Maintain, targetWeightKg = null).hasReachedTarget(50.0))
    }

    @Test
    fun `sums up a month, whatever the order`() {
        assertNull(emptyMap<LocalDate, Double>().weightSummary())
        val summary = mapOf(today to 69.0, today.minusDays(9) to 70.0, today.minusDays(4) to 70.4).weightSummary()!!
        assertEquals(WeightSummary(3, summary.average, 69.0, 70.4, first = 70.0, last = 69.0), summary)
        assertEquals(69.8, summary.average, 0.001)
    }

    @Test
    fun `the profile follows the newest weight, unless the server would refuse it`() {
        val entry = WeightEntry(today, 69.0)
        assertTrue(losing.follows(entry, listOf(WeightEntry(today, 69.5), WeightEntry(today.minusDays(1), 70.0))))
        assertFalse(losing.follows(entry, listOf(WeightEntry(today.plusDays(1), 70.0))))
        assertFalse(losing.follows(entry.copy(weightKg = 62.0), emptyList()))
    }

    @Test
    fun `survives saving and loading`() {
        val entry = WeightEntry(today, 69.35)
        assertEquals(entry, entry.toFields().toWeightEntry())
        assertEquals(70.0, mapOf("day" to "2026-12-26", "weightKg" to 70L).toWeightEntry()!!.weightKg, 0.0)
        assertNull(mapOf("day" to "someday", "weightKg" to 70.0).toWeightEntry())
        assertNull(mapOf("day" to "2026-12-26").toWeightEntry())
    }
}
