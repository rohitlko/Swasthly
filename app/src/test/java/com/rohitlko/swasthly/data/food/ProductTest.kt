package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ProductTest {

    private val numbers = """"energy-kcal_100g":437,"proteins_100g":10.4,"carbohydrates_100g":44.5,"fat_100g":15.7"""

    private fun read(product: String) = readProduct("8901058851298", """{"status":1,"product":{$product}}""")

    @Test
    fun `a complete product is read`() {
        val answer = read(
            """"product_name":"Maggi  Noodles","brands":"Maggi, Nestle","serving_quantity":"70",
               "product_quantity":280,"nutriments":{$numbers}""",
        )
        assertEquals(ProductLookup.Found(testNoodles), answer)
    }

    @Test
    fun `the brand is added when the name doesn't mention it`() {
        fun nameOf(name: String, brand: String) =
            (read(""""product_name":"$name","brands":"$brand","nutriments":{$numbers}""") as ProductLookup.Found)
                .product.name
        assertEquals("Parle Marie", nameOf("Marie", "Parle"))
        assertEquals("Coca-Cola Original", nameOf("Coca-Cola Original", "COCA-COLA SERVICES"))
    }

    @Test
    fun `kilojoules are converted when calories are missing`() {
        val answer = read(
            """"product_name":"Tea","nutriments":{"energy_100g":418.4,"proteins_100g":0,"carbohydrates_100g":25,"fat_100g":0}""",
        ) as ProductLookup.Found
        assertEquals(Nutrients(100.0, 0.0, 25.0, 0.0), answer.product.per100g)
        assertNull(answer.product.servingGrams)
    }

    @Test
    fun `vitamins are converted from grams, and impossible ones left out`() {
        val more = """"fiber_100g":2.5,"salt_100g":"1.1","iron_100g":0.0021,"vitamin-b12_100g":0.0000025,"sugars_100g":250"""
        val answer = read(""""product_name":"Noodles","nutriments":{$numbers,$more}""") as ProductLookup.Found
        assertEquals(
            mapOf(Nutrient.Fibre to 2.5, Nutrient.Iron to 2.1, Nutrient.VitaminB12 to 2.5, Nutrient.Salt to 1.1),
            answer.product.per100g.more,
        )
    }

    @Test
    fun `missing or impossible numbers aren't trusted`() {
        val incomplete = ProductLookup.Incomplete("Tea")
        assertEquals(incomplete, read(""""product_name":"Tea""""))
        assertEquals(incomplete, read(""""product_name":"Tea","nutriments":{"energy-kcal_100g":50}"""))
        assertEquals(incomplete, read(""""product_name":"Tea","nutriments":{${numbers.replace("437", "1545")}}"""))
        assertEquals(incomplete, read(""""product_name":"Tea","nutriments":{${numbers.replace("44.5", "90")}}"""))
        assertEquals(ProductLookup.Incomplete(null), read(""""product_name":"","nutriments":{$numbers}"""))
        assertEquals(ProductLookup.Incomplete(null), read(""""product_name":null,"nutriments":{$numbers}"""))
    }

    @Test
    fun `unknown products and broken answers are told apart`() {
        assertEquals(ProductLookup.NotFound, readProduct("1", """{"status":0,"status_verbose":"no code"}"""))
        assertEquals(ProductLookup.Failed, readProduct("1", "<html>Too busy</html>"))
    }

    @Test
    fun `a product has a serving, a pack and grams`() {
        val food = testNoodles.toFood()
        assertEquals(listOf("1 serving", "1 pack"), food.portions.map { it.label })
        assertEquals(305.9, food.amount(food.portions[0], 1.0)!!.nutrients.calories, 0.001)
        assertEquals(listOf("1 serving"), testNoodles.copy(packGrams = 70.0).toFood().portions.map { it.label })
        assertEquals("8901058851298", barcodeOf(food.key))
        assertNull(barcodeOf("usda:1"))
    }

    @Test
    fun `typed products survive being saved and loaded`() {
        assertEquals(testNoodles, testNoodles.toFields().toProduct(testNoodles.barcode))
        val noWeights = testNoodles.copy(servingGrams = null, packGrams = null)
        assertFalse(noWeights.toFields().containsKey("servingGrams"))
        assertEquals(noWeights, noWeights.toFields().toProduct(testNoodles.barcode))
        assertNull(emptyMap<String, Any?>().toProduct("1"))
    }
}
