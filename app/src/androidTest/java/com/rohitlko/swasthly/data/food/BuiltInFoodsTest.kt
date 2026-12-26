package com.rohitlko.swasthly.data.food

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.rohitlko.swasthly.domain.Nutrient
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
    fun foodsKnowTheirVitamins() = runBlocking {
        val spinach = foods.search("spinach raw").first()
        val more = foods.find(spinach.key)!!.per100g!!.more
        assertEquals(Nutrient.entries.toSet(), more.keys)
        assertEquals(482.9, more.getValue(Nutrient.VitaminK), 0.001)
        assertEquals(0.2775, more.getValue(Nutrient.Salt), 0.001)
        assertEquals(mapOf(spinach.key to more), foods.more(listOf(spinach.key, "dish:1", "usda:1")))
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
    fun dryStaplesForRecipesAreFound() = runBlocking {
        val expected = mapOf(
            "lentils" to "Lentils, dry",
            "dry lentils" to "Lentils, dry",
            "masoor dal" to "Masoor dal (red lentils), dry",
            "toor dal" to "Toor dal (pigeon peas), dry",
            "arhar" to "Toor dal (pigeon peas), dry",
            "moong" to "Moong dal (mung beans), dry",
            "urad dal" to "Urad dal (black gram), dry",
            "chana dal" to "Chickpeas (chana), dry",
            "rajma" to "Kidney beans (rajma), dry",
            "raw rice" to "Rice, white, dry",
            "atta" to "Atta (whole wheat flour)",
            "maida" to "Maida (white wheat flour)",
            "besan" to "Chickpea flour (besan)",
            "sooji" to "Semolina (sooji), dry",
            "sabudana" to "Tapioca pearls (sabudana), dry",
        )
        expected.forEach { (query, name) ->
            val results = foods.search(query).map { it.name }
            assertTrue("$query gave ${results.take(8)}", name in results.take(8))
        }
        assertEquals("Atta (whole wheat flour)", foods.search("atta").first().name)
        val lentils = foods.find("usda:172420")!!
        assertEquals(352.0, lentils.per100g!!.calories, 0.0)
        assertEquals(listOf("1 cup", "1 tablespoon"), lentils.portions.map { it.label })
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
