package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTest {

    private fun food(name: String, vararg more: Pair<Nutrient, Double>) =
        EatenFood("usda:$name", name, Nutrients(100.0, 1.0, 1.0, 1.0, mapOf(*more)))

    @Test
    fun `adds up what is known and counts what isn't`() {
        val foods = listOf(
            food("Dal", Nutrient.Iron to 6.0), food("Whey"), food("Egg", Nutrient.Iron to 2.0),
            food("Dal", Nutrient.Iron to 3.0), food("Oil", Nutrient.Iron to 0.0),
        )
        val iron = intakeOf(Nutrient.Iron, foods)
        assertEquals(11.0, iron.amount, 0.001)
        assertEquals(1, iron.unknown)
        assertEquals(5, iron.foods)
        assertEquals(11f / 14f, iron.share, 0.001f)
        assertEquals(listOf("Dal" to 9.0, "Egg" to 2.0), iron.sources.map { it.name to it.amount })
        assertFalse(intakeOf(Nutrient.Zinc, foods).isKnown)
    }

    @Test
    fun `several days become an average`() {
        val iron = intakeOf(Nutrient.Iron, listOf(food("Dal", Nutrient.Iron to 6.0), food("Dal", Nutrient.Iron to 3.0)), days = 3)
        assertEquals(3.0, iron.amount, 0.001)
        assertEquals(3.0, iron.sources.single().amount, 0.001)
    }

    @Test
    fun `a total only has what every part has`() {
        val dal = food("Dal", Nutrient.Iron to 6.0, Nutrient.Zinc to 1.0).nutrients
        val total = listOf(dal, food("Egg", Nutrient.Iron to 2.0).nutrients).total()
        assertEquals(mapOf(Nutrient.Iron to 8.0), total.more)
        assertEquals(dal, listOf(dal).total())
        assertEquals(3.0, (dal * 0.5).more.getValue(Nutrient.Iron), 0.001)
        assertTrue(emptyList<Nutrients>().total().more.isEmpty())
    }
}
