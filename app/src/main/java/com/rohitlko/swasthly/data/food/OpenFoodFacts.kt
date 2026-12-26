package com.rohitlko.swasthly.data.food

import android.content.Context
import android.util.Log
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val FIELDS =
    "product_name,brands,serving_quantity,product_quantity,nutriments"
private const val TIMEOUT_MILLIS = 10_000
private const val KJ_PER_CALORIE = 4.184

private val MORE_FIELDS = mapOf(
    Nutrient.Fibre to "fiber", Nutrient.Potassium to "potassium", Nutrient.Calcium to "calcium", Nutrient.Iron to "iron",
    Nutrient.Magnesium to "magnesium", Nutrient.Zinc to "zinc", Nutrient.VitaminA to "vitamin-a",
    Nutrient.VitaminC to "vitamin-c", Nutrient.VitaminD to "vitamin-d", Nutrient.VitaminB12 to "vitamin-b12",
    Nutrient.VitaminK to "vitamin-k", Nutrient.Folate to "vitamin-b9", Nutrient.Sugar to "sugars",
    Nutrient.SaturatedFat to "saturated-fat", Nutrient.Salt to "salt",
)

fun openFoodFactsPage(barcode: String) = "https://world.openfoodfacts.org/product/$barcode"

/**
 * Data from Open Food Facts, under the Open Database License: show the credit, and keep it apart
 * from the USDA list. Only the barcode is sent, never anything about the user.
 */
@Singleton
class OpenFoodFacts @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProductDatabase {

    private val answers = ConcurrentHashMap<String, ProductLookup>()

    override fun remembered(barcode: String): ProductLookup? = answers[barcode]

    override suspend fun lookUp(barcode: String): ProductLookup {
        answers[barcode]?.let { return it }
        val answer = withContext(Dispatchers.IO) { ask(barcode) }
        // "Not found" isn't kept: someone may add the product.
        if (answer is ProductLookup.Found || answer is ProductLookup.Incomplete) answers[barcode] = answer
        return answer
    }

    private fun ask(barcode: String): ProductLookup {
        val url = URL("https://world.openfoodfacts.org/api/v2/product/$barcode?fields=$FIELDS")
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("User-Agent", userAgent())
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    readProduct(barcode, connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_NOT_FOUND -> ProductLookup.NotFound
                else -> ProductLookup.Failed.also { Log.w("OpenFoodFacts", "Server answered $code") }
            }
        } catch (e: IOException) {
            Log.w("OpenFoodFacts", "Couldn't connect: ${e.javaClass.simpleName}")
            ProductLookup.Failed
        } finally {
            connection.disconnect()
        }
    }

    /** Open Food Facts asks every app to say who it is. */
    private fun userAgent(): String {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        return "Swasthly/$version"
    }
}

internal fun readProduct(barcode: String, json: String): ProductLookup {
    val product = try {
        JSONObject(json).optJSONObject("product")
    } catch (_: JSONException) {
        return ProductLookup.Failed
    } ?: return ProductLookup.NotFound

    val name = product.readName()
    val per100g = product.optJSONObject("nutriments")?.readNutrients()
    if (name == null || per100g == null) return ProductLookup.Incomplete(name)
    return ProductLookup.Found(
        Product(
            barcode = barcode,
            name = name,
            per100g = per100g.rounded(),
            servingGrams = product.number("serving_quantity")?.takeIf { it > 0 && it <= MAX_FOOD_GRAMS },
            packGrams = product.number("product_quantity")?.takeIf { it > 0 && it <= MAX_FOOD_GRAMS },
        ),
    )
}

/** Puts the brand in front, unless the name already mentions it: "Parle Marie", "Maggi Noodles". */
private fun JSONObject.readName(): String? {
    val name = text("product_name") ?: return null
    val brand = text("brands")?.substringBefore(',')?.trim().orEmpty()
    val isMentioned = brand.isEmpty() || name.contains(brand.substringBefore(' '), ignoreCase = true)
    return (if (isMentioned) name else "$brand $name").take(MAX_PRODUCT_NAME).trim()
}

/** Null if a number is missing or can't be right. */
private fun JSONObject.readNutrients(): Nutrients? = Nutrients(
    calories = number("energy-kcal_100g") ?: number("energy_100g")?.div(KJ_PER_CALORIE) ?: return null,
    protein = number("proteins_100g") ?: return null,
    carbs = number("carbohydrates_100g") ?: return null,
    fat = number("fat_100g") ?: return null,
    more = buildMap {
        MORE_FIELDS.forEach { (nutrient, field) ->
            // Open Food Facts always answers in grams. More than the whole food is a typing mistake.
            number("${field}_100g")?.takeIf { it in 0.0..100.0 }?.let { put(nutrient, it * nutrient.unit.perGram) }
        }
    },
).takeIf { it.isPossiblePer100g() }

private fun JSONObject.text(key: String): String? =
    if (isNull(key)) null else optString(key).replace(Regex("\\s+"), " ").trim().ifEmpty { null }

/** Numbers sometimes arrive as text. */
private fun JSONObject.number(key: String): Double? = optDouble(key).takeIf { it.isFinite() }
