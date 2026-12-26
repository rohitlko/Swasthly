package com.rohitlko.swasthly.data.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class FoodEntryTest {

    @Test
    fun `an entry survives being saved and loaded`() {
        assertEquals(testDalEntry, testDalEntry.toFields().toFoodEntry("e1"))
    }

    @Test
    fun `an entry in grams has no portion field, as the security rules require`() {
        val inGrams = testDalEntry.copy(portion = null, quantity = 360.0)
        assertFalse(inGrams.toFields().containsKey("portion"))
        assertEquals(inGrams, inGrams.toFields().toFoodEntry("e1"))
    }

    @Test
    fun `broken entries are skipped instead of crashing`() {
        assertNull(emptyMap<String, Any?>().toFoodEntry("e1"))
        assertNull((testDalEntry.toFields() + ("day" to "soon")).toFoodEntry("e1"))
        assertNull((testDalEntry.toFields() + ("grams" to 0)).toFoodEntry("e1"))
    }

    @Test
    fun `the meal is suggested from the time`() {
        val expected = mapOf(
            3 to Meal.Snack, 4 to Meal.Breakfast, 10 to Meal.Breakfast, 11 to Meal.Lunch, 15 to Meal.Lunch,
            16 to Meal.Snack, 18 to Meal.Dinner, 22 to Meal.Dinner, 23 to Meal.Snack,
        )
        expected.forEach { (hour, meal) -> assertEquals("$hour", meal, Meal.suggestedAt(LocalTime.of(hour, 59))) }
    }
}
