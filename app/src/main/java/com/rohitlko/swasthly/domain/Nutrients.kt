package com.rohitlko.swasthly.domain

import kotlin.math.roundToInt

/** Protein, carbs and fat are in grams. */
data class Nutrients(
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    /** Everything else that is known. A nutrient that isn't in here isn't known, which isn't the same as zero. */
    val more: Map<Nutrient, Double> = emptyMap(),
) {
    operator fun plus(other: Nutrients) = Nutrients(
        calories = calories + other.calories,
        protein = protein + other.protein,
        carbs = carbs + other.carbs,
        fat = fat + other.fat,
        // Only known if it's known for both.
        more = more.filterKeys { it in other.more }.mapValues { (nutrient, amount) -> amount + other.more.getValue(nutrient) },
    )

    operator fun times(factor: Double) = Nutrients(
        calories = calories * factor,
        protein = protein * factor,
        carbs = carbs * factor,
        fat = fat * factor,
        more = more.mapValues { it.value * factor },
    )

    companion object {
        val Zero = Nutrients(0.0, 0.0, 0.0, 0.0)
    }
}

fun Iterable<Nutrients>.total(): Nutrients = reduceOrNull(Nutrients::plus) ?: Nutrients.Zero

/** Where the calories come from, in percent. */
data class MacroShares(val protein: Int, val carbs: Int, val fat: Int)

/** Null without any. A gram of fat has 9 calories, and a gram of protein or carbs 4. */
fun Nutrients.macroShares(): MacroShares? {
    val total = protein * 4 + carbs * 4 + fat * 9
    if (total <= 0) return null
    val proteinShare = (protein * 400 / total).roundToInt()
    val fatShare = (fat * 900 / total).roundToInt()
    // The rest, so they always add up to 100.
    return MacroShares(proteinShare, (100 - proteinShare - fatShare).coerceAtLeast(0), fatShare)
}
