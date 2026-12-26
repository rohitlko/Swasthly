package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MyFoodTest {

    @Test
    fun `a dish can be logged by serving or by weight`() {
        val food = testDish.toFood()
        val serving = food.portions.single()

        assertEquals(300.0, food.amount(serving, 1.0)!!.nutrients.calories, 0.001)
        assertEquals(300.0, food.amount(serving, 1.0)!!.grams!!, 0.001)
        assertEquals(150.0, food.amount(null, 150.0)!!.nutrients.calories, 0.001)
    }

    @Test
    fun `without a cooked weight, only servings work`() {
        val food = testDish.copy(cookedGrams = null).toFood()

        assertNull(food.amount(null, 100.0))
        val amount = food.amount(food.portions.single(), 1.5)!!
        assertNull(amount.grams)
        assertEquals(450.0, amount.nutrients.calories, 0.001)
    }

    @Test
    fun `amounts the server would refuse aren't usable`() {
        val food = testDish.copy(cookedGrams = null).toFood()
        val serving = food.portions.single()
        assertNull(food.amount(serving, 0.0))
        assertNull(food.amount(serving, 101.0)) // More than 30,000 calories.
        assertNull(testDal.amount(testDal.portions.first(), 13.0)) // More than 3 kg.
    }

    @Test
    fun `a saved meal uses the newest version of a dish, and keeps a deleted one`() {
        val current = testMeal.withCurrent(listOf(testDish))
        assertEquals(testMeal.items[0], current.items[0])
        assertEquals(Nutrients(600.0, 20.0, 80.0, 10.0), current.items[1].nutrients)
        assertEquals(1122.0, current.nutrients.calories, 0.001)

        assertEquals(testMeal, testMeal.withCurrent(emptyList()))
    }

    @Test
    fun `an amount in grams is kept if the dish no longer has a weight`() {
        val inGrams = testMeal.copy(items = listOf(testMeal.items[1].copy(portion = null, quantity = 600.0)))
        assertEquals(inGrams, inGrams.withCurrent(listOf(testDish.copy(cookedGrams = null))))
    }

    @Test
    fun `dishes and meals survive being saved and loaded`() {
        assertEquals(testDish, testDish.toFields().toDish("d1"))
        assertFalse(testDish.toFields().containsKey("picture"))
        val withPicture = testDish.copy(picture = "🍲")
        assertEquals(withPicture, withPicture.toFields().toDish("d1"))
        assertEquals("🍲", withPicture.toFood().picture)
        val typed = testDish.copy(ingredients = emptyList(), cookedGrams = null)
        assertFalse(typed.toFields().containsKey("cookedGrams"))
        assertEquals(typed, typed.toFields().toDish("d1"))
        assertEquals(testMeal, testMeal.toFields().toSavedMeal("m1"))
    }

    @Test
    fun `an entry without a weight survives, but needs a portion`() {
        val entry = testDalEntry.copy(foodKey = "dish:d1", portion = "1 serving", grams = null)
        assertEquals(entry, entry.toFields().toFoodEntry("e1"))
        assertNull((entry.toFields() - "portion").toFoodEntry("e1"))
    }

    @Test
    fun `vitamins survive being saved, and odd ones are skipped`() {
        val entry = testDalEntry.copy(nutrients = testDalEntry.nutrients.copy(more = mapOf(Nutrient.Iron to 9.5, Nutrient.VitaminB12 to 0.0)))
        assertEquals(entry, entry.toFields().toFoodEntry("e1"))
        assertFalse(testDalEntry.toFields().containsKey("more"))
        val odd = testDalEntry.toFields() + ("more" to mapOf("iron" to "9", "zinc" to -1, "newer" to 3, "salt" to 1))
        assertEquals(mapOf(Nutrient.Salt to 1.0), odd.toFoodEntry("e1")!!.nutrients.more)
    }

    @Test
    fun `broken dishes and meals are skipped instead of crashing`() {
        assertNull(emptyMap<String, Any?>().toDish("d1"))
        assertNull((testDish.toFields() + ("servings" to 0)).toDish("d1"))
        assertNull((testDish.toFields() + ("ingredients" to listOf("rice"))).toDish("d1"))
        assertNull((testMeal.toFields() + ("items" to listOf(mapOf("name" to "x")))).toSavedMeal("m1"))
    }
}
