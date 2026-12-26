package com.rohitlko.swasthly.domain

import kotlin.math.roundToInt

/** Protein, carbs and fat are in grams. */
data class Nutrients(
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
) {
    operator fun plus(other: Nutrients) = Nutrients(
        calories = calories + other.calories,
        protein = protein + other.protein,
        carbs = carbs + other.carbs,
        fat = fat + other.fat,
    )

    operator fun times(factor: Double) = Nutrients(
        calories = calories * factor,
        protein = protein * factor,
        carbs = carbs * factor,
        fat = fat * factor,
    )

    companion object {
        val Zero = Nutrients(0.0, 0.0, 0.0, 0.0)
    }
}

fun Iterable<Nutrients>.total(): Nutrients = fold(Nutrients.Zero, Nutrients::plus)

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
