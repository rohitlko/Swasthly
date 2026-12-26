package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.food.readCredits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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
        val all = FOOD_PHOTOS + FOOD_PICTURES
        assertEquals(all.size, all.distinctBy { it.key }.size)
        // The security rules allow 10.
        assertEquals(emptyList<FoodPicture>(), all.filter { it.key.length > 10 })
        all.forEach { assertEquals(it, savedPicture(it.key)) }
    }

    @Test
    fun `common foods have the right photo`() = listOf(
        "Dal" to "dal", "Chicken biryani" to "biryani", "Poha" to "poha", "Bread, chappatti or roti" to "roti", "Butter chicken" to "butterchkn",
        "Masala dosa" to "dosa", "Samosas" to "samosa", "Masala chai" to "chai", "Strawberries, raw" to "strawberry", "Potatoes" to "potato",
        "Sweet potato fries" to null, "Potato, french fries, school" to "fries",
        "Dal tadka" to "dal", "Cheese, paneer" to "paneer", "Cheese, Cheddar" to "cheese", "Orange juice, 100%" to "orangejuic", "Tomato, raw" to "tomato",
    ).forEach { (name, photo) -> assertEquals(name, photo, foodPicture(name)?.photo) }

    @Test
    fun `no photo is better than the wrong one`() = listOf(
        "Duck, roasted", "Apple juice", "White wine", "Potato salad", "Tomato soup", "Ghee", "Chocolate milk", "Banana bread", "Almonds", "Halwa",
        "Pork and vegetables", "Wine, white", "Taro chips", "Egg, whole, fried", "Stuffed grape leaves", "Muffin, English", "Iced coffee",
    ).forEach { assertNull(it, checkNotNull(foodPicture(it)) { it }.photo) }

    @Test
    fun `every photo is in the app and has its credit`() {
        val folder = File("src/main/assets/food_photos")
        val credits = readCredits(folder.resolve("credits.json").readText())
        val photos = FOOD_PHOTOS.map { it.photo }.toSet()
        assertEquals(photos, credits.map { it.id }.toSet())
        assertEquals(photos, folder.listFiles()!!.filter { it.extension == "webp" }.map { it.nameWithoutExtension }.toSet())
        for (credit in credits) {
            assertTrue(credit.name, credit.page.startsWith("https://commons.wikimedia.org/wiki/File:"))
            assertTrue(credit.name, Regex("CC0|Public domain|CC BY [234]\\.[05]").matches(credit.license))
            if (credit.license.startsWith("CC BY")) assertTrue(credit.name, credit.licenseUrl != null && credit.artist != "Unknown")
        }
    }
}
