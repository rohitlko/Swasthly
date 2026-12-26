package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.flow.Flow

private const val BARCODE_PREFIX = "barcode:"

// The security rules use the same limits.
const val MAX_PRODUCT_NAME = 100
const val MAX_CALORIES_PER_100G = 950.0

fun barcodeKey(barcode: String): String = BARCODE_PREFIX + barcode

/** Null if the food isn't a packaged product. */
fun barcodeOf(foodKey: String): String? =
    foodKey.takeIf { it.startsWith(BARCODE_PREFIX) }?.removePrefix(BARCODE_PREFIX)

/** A packaged food. For drinks, 1 ml counts as 1 g. */
data class Product(
    val barcode: String,
    val name: String,
    val per100g: Nutrients,
    val servingGrams: Double?,
    val packGrams: Double?,
) {
    fun toFood() = Food(
        key = barcodeKey(barcode),
        name = name,
        per100g = per100g,
        portions = listOfNotNull(
            servingGrams?.let { portion("1 serving", it) },
            packGrams?.takeIf { it != servingGrams }?.let { portion("1 pack", it) },
        ),
    )

    private fun portion(label: String, grams: Double) = Portion(label, grams, per100g * (grams / 100))
}

/** Protein, carbs and fat can't weigh more than the food. Labels round, so a little extra is fine. */
fun Nutrients.isPossiblePer100g(): Boolean =
    calories in 0.0..MAX_CALORIES_PER_100G &&
        minOf(protein, carbs, fat) >= 0 && protein + carbs + fat <= 105

sealed interface ProductLookup {
    data class Found(val product: Product) : ProductLookup

    /** Listed, but without usable numbers. */
    data class Incomplete(val name: String?) : ProductLookup

    data object NotFound : ProductLookup

    /** No internet, or the service isn't working. */
    data object Failed : ProductLookup
}

/** Open Food Facts, a public database anyone can edit. */
interface ProductDatabase {
    suspend fun lookUp(barcode: String): ProductLookup

    /** The answer from an earlier lookup, if there was one since the app started. */
    fun remembered(barcode: String): ProductLookup?
}

/** Products the user typed from the packet. They win over Open Food Facts. */
interface MyProductsRepository {
    /** Null if the user has no numbers for this product, or they couldn't be loaded. */
    fun observe(userId: String, barcode: String): Flow<Product?>

    /** Returns false if the server refused. */
    suspend fun save(userId: String, product: Product): Boolean

    /** Returns false if the server refused. */
    suspend fun delete(userId: String, barcode: String): Boolean
}
