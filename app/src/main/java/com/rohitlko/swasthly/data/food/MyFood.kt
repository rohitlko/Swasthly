package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.roundTo2Decimals
import com.rohitlko.swasthly.domain.total
import java.time.LocalDate
import kotlin.math.roundToLong

// The security rules use the same limits.
const val MAX_FOOD_CALORIES = 30_000.0
const val MAX_DISH_CALORIES = 100_000.0
const val MAX_DISH_GRAMS = 30_000.0
const val MAX_DISH_SERVINGS = 100.0
const val MAX_INGREDIENTS = 50
const val MAX_MEAL_ITEMS = 30
const val MAX_MY_FOOD_NAME = 60

private const val DISH_PREFIX = "dish:"

fun isDishKey(foodKey: String): Boolean = foodKey.startsWith(DISH_PREFIX)

/** Some amount of a food: an ingredient, or part of a saved meal. */
data class FoodAmount(
    val foodKey: String,
    val name: String,
    /** Null when the quantity is in grams. */
    val portion: String?,
    val quantity: Double,
    /** Null if the weight isn't known, which only happens for the user's own dishes. */
    val grams: Double?,
    /** For the whole amount. */
    val nutrients: Nutrients,
)

/** Null if the amount isn't usable. Without a portion, the quantity is in grams. */
fun Food.amount(portion: Portion?, quantity: Double): FoodAmount? {
    if (quantity <= 0 || quantity > MAX_FOOD_GRAMS) return null
    val grams = if (portion == null) quantity else portion.grams?.times(quantity)
    val nutrients = when (portion) {
        null -> per100g?.times(quantity / 100)
        else -> portion.nutrients * quantity
    } ?: return null
    val isTooMuch = (grams ?: 0.0) > MAX_FOOD_GRAMS ||
        nutrients.calories > MAX_FOOD_CALORIES ||
        maxOf(nutrients.protein, nutrients.carbs, nutrients.fat) > MAX_FOOD_GRAMS
    if (isTooMuch) return null
    return FoodAmount(key, name, portion?.label, quantity, grams, nutrients.rounded())
}

/** Something the user cooks. */
data class Dish(
    /** Empty until it's saved for the first time. */
    val id: String,
    val name: String,
    /** Empty if the user typed the numbers. */
    val ingredients: List<FoodAmount>,
    val servings: Double,
    /** Weight of the whole cooked dish. Water changes the weight, but not the calories. */
    val cookedGrams: Double?,
    /** For the whole dish. */
    val nutrients: Nutrients,
    val createdAtMillis: Long,
    /** An emoji the user chose. Null means the name decides. */
    val picture: String? = null,
) {
    val key: String get() = DISH_PREFIX + id
    val perServing: Nutrients get() = nutrients * (1 / servings)

    fun toFood() = Food(
        key = key,
        name = name,
        per100g = cookedGrams?.let { nutrients * (100 / it) },
        portions = listOf(Portion("1 serving", cookedGrams?.div(servings), perServing)),
        picture = picture,
    )
}

/** The pictures the user chose, by food key. */
fun List<Dish>?.pictures(): Map<String, String> =
    orEmpty().mapNotNull { dish -> dish.picture?.let { dish.key to it } }.toMap()

/** Foods the user often eats together. */
data class SavedMeal(
    /** Empty until it's saved for the first time. */
    val id: String,
    val name: String,
    val items: List<FoodAmount>,
    val createdAtMillis: Long,
) {
    val nutrients: Nutrients get() = items.map { it.nutrients }.total()

    /** Uses today's version of the user's dishes, in case a recipe changed. */
    fun withCurrent(dishes: List<Dish>): SavedMeal = copy(
        items = items.map { item ->
            val food = dishes.find { it.key == item.foodKey }?.toFood()
            val portion = food?.portions?.find { it.label == item.portion }
            val isStillPossible = item.portion == null || portion != null
            food?.takeIf { isStillPossible }?.amount(portion, item.quantity) ?: item
        },
    )
}

fun FoodAmount.toEntry(day: LocalDate, meal: Meal, createdAtMillis: Long, id: String = "") = FoodEntry(
    id = id,
    day = day,
    meal = meal,
    foodKey = foodKey,
    name = name,
    portion = portion,
    quantity = quantity,
    grams = grams,
    nutrients = nutrients,
    createdAtMillis = createdAtMillis,
)

fun FoodEntry.toAmount() = FoodAmount(foodKey, name, portion, quantity, grams, nutrients)

internal fun Nutrients.rounded() = Nutrients(
    calories = roundTo2Decimals(calories),
    protein = roundTo2Decimals(protein),
    carbs = roundTo2Decimals(carbs),
    fat = roundTo2Decimals(fat),
    // Some vitamins come in tiny amounts.
    more = more.mapValues { (it.value * 1_000).roundToLong() / 1_000.0 },
)
