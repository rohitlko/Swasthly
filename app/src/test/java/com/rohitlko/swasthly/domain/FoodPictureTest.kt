package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodPictureTest {

    private fun check(vararg expected: Pair<String, String>) =
        expected.forEach { (name, emoji) -> assertEquals(name, emoji, foodPicture(name)?.emoji) }

    @Test
    fun `the last word that is a food decides`() = check(
        "Tomato soup" to "🍲", "Chicken sandwich" to "🥪", "Milk chocolate" to "🍫", "Chocolate milk" to "🥛",
        "Peanut butter" to "🥜", "Sweet potato" to "🍠", "Sweet potato fries" to "🍟", "Hot dog" to "🌭",
    )

    @Test
    fun `the food itself wins over what comes with it`() = check(
        "Fish, baked, with cheese" to "🐟", "Beef with vegetables excluding carrots" to "🥩",
        "Pasta with tomato-based sauce" to "🍝", "Idli (rice cake)" to "🍚", "Egg, whole, boiled or poached" to "🍳",
    )

    @Test
    fun `knows Indian dishes`() = check(
        "Dal" to "🍛", "Moong dal (mung beans), dry" to "🍛", "poha" to "🍛", "Masala dosa" to "🫓",
        "Bread, chappatti or roti" to "🫓", "Chicken biryani" to "🍛", "Butter chicken" to "🍛", "Samosas" to "🥟",
        "gulab jamun" to "🍮", "Lassi" to "🥛", "Masala chai" to "☕", "maggi" to "🍜",
    )

    @Test
    fun `finds plurals`() = check("Cherries, raw" to "🍒", "Strawberries" to "🍓", "Eggs" to "🍳", "Tomatoes" to "🍅")

    @Test
    fun `nothing fits, or a saved picture is unknown`() {
        assertNull(foodPicture("Usual lunch"))
        assertNull(foodPicture(""))
        assertEquals(PLATE, savedPicture("?"))
        assertEquals("🍞", savedPicture("🫓").older)
    }

    @Test
    fun `every picture can be saved, and is only offered once`() {
        assertEquals(FOOD_PICTURES.size, FOOD_PICTURES.distinctBy { it.emoji }.size)
        // The security rules allow 10.
        assertEquals(emptyList<FoodPicture>(), FOOD_PICTURES.filter { it.emoji.length > 10 })
    }
}
