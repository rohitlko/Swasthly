package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.Units
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterTest {

    @Test
    fun `suggested goal follows weight within limits`() {
        assertEquals(2500, suggestedWaterGoalMl(72.0))
        assertEquals(1500, suggestedWaterGoalMl(35.0))
        assertEquals(3500, suggestedWaterGoalMl(150.0))
    }

    @Test
    fun `fluid ounces convert both ways`() {
        assertEquals(237, shownToMl(8.0, Units.Imperial))
        assertEquals(473, shownToMl(16.0, Units.Imperial))
        assertEquals(24, mlToShown(3 * 237, Units.Imperial))
    }

    @Test
    fun `ml stay as they are`() {
        assertEquals(250, shownToMl(250.0, Units.Metric))
        assertEquals(250, mlToShown(250, Units.Metric))
    }
}
