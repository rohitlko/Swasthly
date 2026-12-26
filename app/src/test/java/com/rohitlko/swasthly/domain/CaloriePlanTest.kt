package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.testProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The expected numbers were worked out by hand from the published formula. */
class CaloriePlanTest {

    private val today = LocalDate.of(2026, 12, 25)

    private val man = testProfile.copy(
        sex = Sex.Male,
        birthDate = LocalDate.of(1996, 6, 1),
        heightCm = 180.0,
        weightKg = 80.0,
        activityLevel = ActivityLevel.Active,
        goal = Goal.Gain,
        targetWeightKg = 85.0,
        weeklyPaceKg = 0.25,
    )

    @Test
    fun `woman losing half a kilo a week`() {
        val plan = calculateCaloriePlan(testProfile, today)

        assertEquals(1390, plan.resting)
        assertEquals(1910, plan.maintenance)
        assertEquals(-550, plan.goalAdjustment)
        assertEquals(1360, plan.target)
        assertFalse(plan.isLimited)
        assertEquals(0.5, plan.expectedWeeklyLossKg, 0.001)
    }

    @Test
    fun `man gaining a quarter of a kilo a week`() {
        val plan = calculateCaloriePlan(man, today)

        assertEquals(1780, plan.resting)
        assertEquals(2760, plan.maintenance)
        assertEquals(275, plan.goalAdjustment)
        assertEquals(3040, plan.target)
        assertEquals(0.0, plan.expectedWeeklyLossKg, 0.0)
    }

    @Test
    fun `maintaining means eating what you use`() {
        val plan = calculateCaloriePlan(
            man.copy(goal = Goal.Maintain, targetWeightKg = null, weeklyPaceKg = null),
            today,
        )
        assertEquals(plan.maintenance, plan.target)
        assertEquals(0, plan.goalAdjustment)
    }

    @Test
    fun `more activity always means more calories`() {
        val targets = ActivityLevel.entries.map {
            calculateCaloriePlan(testProfile.copy(activityLevel = it), today).maintenance
        }
        assertEquals(listOf(1670, 1910, 2150, 2400), targets)
    }

    @Test
    fun `a fast pace stops at the safe minimum and shows the slower pace`() {
        val plan = calculateCaloriePlan(testProfile.copy(weeklyPaceKg = 0.75), today)

        assertEquals(1200, plan.target)
        assertTrue(plan.isLimited)
        assertEquals(0.645, plan.expectedWeeklyLossKg, 0.001)
    }

    @Test
    fun `the minimum is higher for men`() {
        val plan = calculateCaloriePlan(
            man.copy(
                weightKg = 60.0,
                heightCm = 160.0,
                activityLevel = ActivityLevel.Sitting,
                goal = Goal.Lose,
                weeklyPaceKg = 0.5,
            ),
            today,
        )
        assertEquals(1500, plan.target)
        assertTrue(plan.isLimited)
    }

    @Test
    fun `no weight loss is promised when the minimum is above what the body uses`() {
        val plan = calculateCaloriePlan(
            testProfile.copy(
                birthDate = LocalDate.of(1966, 1, 1),
                heightCm = 150.0,
                weightKg = 50.0,
                activityLevel = ActivityLevel.Sitting,
            ),
            today,
        )
        assertEquals(1170, plan.maintenance)
        assertEquals(1200, plan.target)
        assertEquals(0.0, plan.expectedWeeklyLossKg, 0.0)
    }

    @Test
    fun `age goes up on the birthday, not before`() {
        val sitting = testProfile.copy(activityLevel = ActivityLevel.Sitting, weightKg = 70.4)
        // At rest: 1399.25 the day before turning 36, then 1394.25.
        assertEquals(1400, calculateCaloriePlan(sitting, LocalDate.of(2026, 5, 30)).resting)
        assertEquals(1390, calculateCaloriePlan(sitting, LocalDate.of(2026, 5, 31)).resting)
    }
}
