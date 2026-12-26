package com.rohitlko.swasthly.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReachesWaterGoalTest {

    @Test
    fun `only the change that crosses the goal counts`() {
        assertTrue(reachesWaterGoal(2_250, 2_500, goalMl = 2_500))
        assertTrue(reachesWaterGoal(0, 3_000, goalMl = 2_500))
        assertFalse(reachesWaterGoal(2_000, 2_250, goalMl = 2_500))
        assertFalse(reachesWaterGoal(2_500, 2_750, goalMl = 2_500))
        assertFalse(reachesWaterGoal(3_000, 2_500, goalMl = 2_500))
    }
}
