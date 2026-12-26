package com.rohitlko.swasthly.domain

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
