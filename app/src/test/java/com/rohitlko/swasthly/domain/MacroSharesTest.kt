package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MacroSharesTest {

    @Test
    fun `shares are of the calories, not of the grams`() {
        assertEquals(MacroShares(protein = 25, carbs = 30, fat = 45), Nutrients(400.0, 25.0, 30.0, 20.0).macroShares())
    }

    @Test
    fun `they add up to 100`() {
        for (grams in 1..60) {
            val shares = Nutrients(0.0, grams.toDouble(), 7.0, 61.0 - grams).macroShares()!!
            assertEquals(100, shares.protein + shares.carbs + shares.fat)
        }
        assertEquals(MacroShares(0, 0, 100), Nutrients(9.0, 0.0, 0.0, 1.0).macroShares())
        assertNull(Nutrients.Zero.macroShares())
    }
}
