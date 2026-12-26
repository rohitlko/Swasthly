package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CaloriesLeftTest {

    @Test
    fun `burnt calories only count when they are added back`() {
        assertEquals(500, CaloriesLeft(2_000, 1_500, 300, addsBurnt = false).left)
        assertEquals(800, CaloriesLeft(2_000, 1_500, 300, addsBurnt = true).left)
    }

    @Test
    fun `eating more than the target is negative and fills the ring`() {
        val over = CaloriesLeft(1_930, 3_652, 164, addsBurnt = false)
        assertEquals(-1_722, over.left)
        assertEquals(1f, over.progress)
        assertEquals(0f, CaloriesLeft(2_000, 0, 0, false).progress)
        assertEquals(0.5f, CaloriesLeft(2_000, 1_500, 1_000, true).progress)
    }
}
