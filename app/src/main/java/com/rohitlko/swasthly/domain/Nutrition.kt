package com.rohitlko.swasthly.domain

enum class NutrientUnit(val perGram: Double) { Gram(1.0), Milligram(1_000.0), Microgram(1_000_000.0) }

/**
 * What's in food besides calories, protein, carbs and fat. [daily] is the EU's general value for
 * adults (Regulation 1169/2011, as printed on packets), and for fibre the EU food authority's.
 * The [key] is what gets stored in Firestore: never change one.
 */
enum class Nutrient(val key: String, val unit: NutrientUnit, val daily: Double, val isLimit: Boolean = false) {
    Fibre("fibre", NutrientUnit.Gram, 25.0),
    Potassium("potassium", NutrientUnit.Milligram, 2_000.0),
    Calcium("calcium", NutrientUnit.Milligram, 800.0),
    Iron("iron", NutrientUnit.Milligram, 14.0),
    Magnesium("magnesium", NutrientUnit.Milligram, 375.0),
    Zinc("zinc", NutrientUnit.Milligram, 10.0),
    VitaminA("vitaminA", NutrientUnit.Microgram, 800.0),
    VitaminC("vitaminC", NutrientUnit.Milligram, 80.0),
    VitaminD("vitaminD", NutrientUnit.Microgram, 5.0),
    VitaminB12("vitaminB12", NutrientUnit.Microgram, 2.5),
    VitaminK("vitaminK", NutrientUnit.Microgram, 75.0),
    Folate("folate", NutrientUnit.Microgram, 200.0),
    Sugar("sugar", NutrientUnit.Gram, 90.0, isLimit = true),
    SaturatedFat("saturatedFat", NutrientUnit.Gram, 20.0, isLimit = true),
    Salt("salt", NutrientUnit.Gram, 6.0, isLimit = true),
}

/** Something eaten, with its nutrients for the whole amount. */
data class EatenFood(val key: String, val name: String, val nutrients: Nutrients)

data class NutrientSource(val key: String, val name: String, val amount: Double)

data class NutrientIntake(
    val nutrient: Nutrient,
    /** From the foods that have a value. */
    val amount: Double,
    val foods: Int,
    /** Foods without a value. They aren't zero, so the real amount can be higher. */
    val unknown: Int,
    /** The foods that gave the most, most first. */
    val sources: List<NutrientSource>,
) {
    val isKnown: Boolean get() = unknown < foods
    val share: Float get() = (amount / nutrient.daily).toFloat()
}

private const val MAX_SOURCES = 5

/** Per day, if the foods are from several [days]. */
fun intakeOf(nutrient: Nutrient, foods: List<EatenFood>, days: Int = 1): NutrientIntake {
    val known = foods.mapNotNull { food -> food.nutrients.more[nutrient]?.let { food to it / days } }
    return NutrientIntake(
        nutrient = nutrient,
        amount = known.sumOf { it.second },
        foods = foods.size,
        unknown = foods.size - known.size,
        sources = known.groupBy({ it.first.key }, { it })
            .map { (key, same) -> NutrientSource(key, same.first().first.name, same.sumOf { it.second }) }
            .filter { it.amount > 0 }
            .sortedByDescending { it.amount }
            .take(MAX_SOURCES),
    )
}
