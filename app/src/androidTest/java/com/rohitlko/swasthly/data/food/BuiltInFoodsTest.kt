package com.rohitlko.swasthly.data.food

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Opens the real food file with Room, which also checks that the tables match. */
class BuiltInFoodsTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.databaseBuilder(context, FoodDatabase::class.java, "foods-test.db")
        .createFromAsset("foods.db")
        .build()
    private val foods = BuiltInFoodRepository(database.foodDao())

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("foods-test.db")
    }

    @Test
    fun everydaySearchesFindTheObviousFood() = runBlocking {
        val expected = mapOf(
            "banana" to "Banana, raw",
            "milk" to "Milk",
            "dal" to "Dal",
            "chapati" to "Bread, chappatti or roti",
            "roti" to "Bread, chappatti or roti",
            "samosa" to "Samosa",
            "idli" to "Idli",
            "chicken biryani" to "Biryani with chicken",
            "curd" to "Yogurt",
            "eggs" to "Egg",
            "white rice" to "Rice, white",
        )
        expected.forEach { (query, name) ->
            val results = foods.search(query).map { it.name }
            assertTrue("$query gave ${results.take(5)}", results.take(5).any { it.startsWith(name) })
        }
    }

    @Test
    fun aFoodHasNutrientsAndPortions() = runBlocking {
        val banana = foods.find("usda:63107010")!!
        assertEquals("Banana, raw", banana.name)
        assertEquals(97.0, banana.per100g!!.calories, 0.0)
        assertEquals("1 banana", banana.portions.first().label)
        assertEquals(126.0, banana.portions.first().grams!!, 0.0)
        assertEquals(122.22, banana.portions.first().nutrients.calories, 0.001)
        assertNull(foods.find("usda:1"))
    }
}
