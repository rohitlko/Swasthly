package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.total

/**
 * Fills in fibre, vitamins and so on for food that was logged before the app saved them: from the
 * built-in list, from a dish's ingredients, or from the same packet logged later. What's left stays
 * without, because it isn't known.
 */
suspend fun FoodRepository.withMore(foods: List<FoodAmount>, dishes: List<Dish>): List<FoodAmount> {
    val used = foods.filter { it.isBare() }.map { it.foodKey }.toSet()
    val needed = dishes.filter { it.key in used && it.nutrients.more.isEmpty() }
    val ingredients = needed.flatMap { it.ingredients }.filter { it.isBare() }.map { it.foodKey }
    val builtIn = more(used + ingredients)
    val dishTotals = dishes.filter { it.key in used }.associate { dish ->
        val isBare = dish.nutrients.more.isEmpty()
        val more = if (isBare) dish.ingredients.map { it.filled(builtIn).nutrients }.total().more else dish.nutrients.more
        dish.key to dish.nutrients.copy(more = more)
    }
    val packets = foods.filter { barcodeOf(it.foodKey) != null && !it.isBare() }.associateBy { it.foodKey }
    return foods.map { food ->
        val dish = dishTotals[food.foodKey]
        val packet = packets[food.foodKey]
        when {
            !food.isBare() -> food
            // The recipe may have changed since, so it's scaled by the calories that were logged.
            dish != null && dish.calories > 0 -> food.with(dish.more, food.nutrients.calories / dish.calories)
            packet?.grams != null && food.grams != null -> food.with(packet.nutrients.more, food.grams / packet.grams)
            else -> food.filled(builtIn)
        }
    }
}

/** The dish with the values of its ingredients, if it was saved without them. */
suspend fun FoodRepository.withMore(dish: Dish): Dish {
    if (dish.nutrients.more.isNotEmpty() || dish.ingredients.isEmpty()) return dish
    val total = withMore(dish.ingredients, emptyList()).map { it.nutrients }.total()
    return dish.copy(nutrients = dish.nutrients.copy(more = total.more))
}

private fun FoodAmount.isBare() = nutrients.more.isEmpty()

private fun FoodAmount.filled(per100g: Map<String, Map<Nutrient, Double>>): FoodAmount {
    val more = per100g[foodKey]
    return if (!isBare() || more == null || grams == null) this else with(more, grams / 100)
}

private fun FoodAmount.with(more: Map<Nutrient, Double>, factor: Double) =
    copy(nutrients = nutrients.copy(more = more.mapValues { it.value * factor }))
