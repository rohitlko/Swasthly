package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchTest {

    private val foods = listOf(
        "Egg roll" to "",
        "Eggnog" to "",
        "Egg, whole, raw" to "",
        "Bread, chappatti or roti" to "chapati phulka",
        "Chicken wing, rotisserie" to "",
        "Rice, white, cooked" to "chawal",
        "Rice, brown, cooked" to "chawal",
        "Fried rice" to "",
        "Beans and white rice" to "",
        "Tomatoes, raw" to "",
        "Crème brûlée" to "",
        "Soybean curd" to "",
        "Yogurt" to "curd dahi",
    ).map { (name, aliases) -> SearchableFood(name, name, 100.0, aliases) }

    private fun search(query: String) = searchFoods(foods, query).map { it.name }

    @Test
    fun `the food itself comes before dishes made with it`() {
        assertEquals(listOf("Egg, whole, raw", "Egg roll", "Eggnog"), search("egg"))
        assertEquals("Beans and white rice", search("rice").last())
        assertEquals("Rice, white, cooked", search("white rice").first())
    }

    @Test
    fun `plurals, capitals and accents don't matter`() {
        assertEquals("Egg, whole, raw", search("EGGS").first())
        assertEquals(listOf("Tomatoes, raw"), search("tomato"))
        assertEquals(listOf("Crème brûlée"), search("creme brulee"))
    }

    @Test
    fun `words work in any order and while still typing`() {
        assertEquals(listOf("Rice, white, cooked"), search("cooked whi rice"))
        assertEquals(listOf("Rice, brown, cooked"), search("bro"))
    }

    @Test
    fun `other names find the food, and whole words win`() {
        assertEquals(listOf("Bread, chappatti or roti"), search("chapati"))
        assertEquals("Bread, chappatti or roti", search("roti").first())
        assertEquals(listOf("Yogurt", "Soybean curd"), search("curd"))
    }

    @Test
    fun `no match and empty searches give nothing`() {
        assertTrue(search("pizza").isEmpty())
        assertTrue(search("  ,").isEmpty())
    }
}
