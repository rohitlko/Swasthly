package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.testProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WayToGoalTest {

    private val today = LocalDate.of(2026, 12, 27)
    private val losing = testProfile.copy(
        goal = Goal.Lose, weightKg = 70.0, targetWeightKg = 62.0, weeklyPaceKg = 0.5, activityLevel = ActivityLevel.VeryActive,
    )

    private fun ends(first: Double, latest: Double = first) =
        WeightEnds(WeightEntry(today.minusDays(30), first), WeightEntry(today, latest))

    @Test
    fun `it starts at the first weigh-in and ends at the target`() {
        val way = wayToGoal(losing, ends(72.0, 70.0), today)!!
        assertEquals(0.2f, way.progress, 0.001f)
        assertEquals(8.0, way.leftKg, 0.001)
        // Eight kilos at half a kilo a week.
        assertEquals(today.plusWeeks(16), way.reachedOn)
    }

    @Test
    fun `gaining works the other way round`() {
        val way = wayToGoal(losing.copy(goal = Goal.Gain, targetWeightKg = 75.0, weeklyPaceKg = 0.25), ends(65.0, 70.0), today)!!
        assertEquals(0.5f, way.progress, 0.001f)
        assertEquals(today.plusWeeks(20), way.reachedOn)
    }

    @Test
    fun `moving away from the target never shows less than nothing`() {
        val way = wayToGoal(losing, ends(68.0, 70.0), today)!!
        assertEquals(0f, way.progress, 0f)
        assertEquals(70.0, way.startKg, 0.0)
    }

    @Test
    fun `a reached target counts, although the profile keeps its old weight`() {
        val way = wayToGoal(losing, ends(72.0, 61.8), today)!!
        assertEquals(1f, way.progress, 0f)
        assertEquals(0.0, way.leftKg, 0.0)
        assertEquals(61.8, way.nowKg, 0.0)
        assertNull(way.reachedOn)
    }

    @Test
    fun `the lowest healthy calories make it slower than the chosen pace`() {
        val sitting = losing.copy(activityLevel = ActivityLevel.Sitting, weeklyPaceKg = 0.75)
        assertTrue(calculateCaloriePlan(sitting, today).isLimited)
        val reachedOn = wayToGoal(sitting, ends(70.0), today)!!.reachedOn
        assertTrue(reachedOn == null || reachedOn > today.plusWeeks(11))
    }

    @Test
    fun `without a target weight there is no way`() {
        assertNull(wayToGoal(losing.copy(goal = Goal.Maintain, targetWeightKg = null, weeklyPaceKg = null), ends(70.0), today))
    }
}
