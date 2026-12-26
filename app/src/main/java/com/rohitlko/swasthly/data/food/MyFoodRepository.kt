package com.rohitlko.swasthly.data.food

import kotlinx.coroutines.flow.Flow

/**
 * The user's own dishes and saved meals. Lists are oldest first, or null if they couldn't be
 * loaded. Functions that change something return false if the server refused.
 */
interface MyFoodRepository {
    fun observeDishes(userId: String): Flow<List<Dish>?>

    /** Adds the dish, or replaces the one with the same id. */
    suspend fun saveDish(userId: String, dish: Dish): Boolean

    suspend fun deleteDish(userId: String, dishId: String): Boolean

    fun observeMeals(userId: String): Flow<List<SavedMeal>?>

    /** Adds the meal, or replaces the one with the same id. */
    suspend fun saveMeal(userId: String, meal: SavedMeal): Boolean

    suspend fun deleteMeal(userId: String, mealId: String): Boolean
}
