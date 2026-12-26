package com.rohitlko.swasthly.ui.food

import android.net.Uri
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rohitlko.swasthly.data.food.Meal
import java.time.LocalDate

const val FOOD_DIARY = "food_diary"
internal const val ARG_DAY = "day"
internal const val ARG_MEAL = "meal"
internal const val ARG_FOOD = "food"
internal const val ARG_ENTRY = "entry"
private const val FOOD_SEARCH = "food_search/{$ARG_DAY}/{$ARG_MEAL}"
private const val ADD_FOOD = "add_food/{$ARG_DAY}/{$ARG_MEAL}?$ARG_FOOD={$ARG_FOOD}"
private const val EDIT_FOOD = "edit_food/{$ARG_DAY}/{$ARG_ENTRY}"

fun NavController.openFoodSearch(day: LocalDate, meal: Meal) =
    navigate("food_search/$day/${meal.key}") { launchSingleTop = true }

fun NavGraphBuilder.foodScreens(navController: NavController) {
    composable(FOOD_DIARY) {
        FoodDiaryScreen(
            onAddFood = navController::openFoodSearch,
            onEdit = { entry ->
                navController.navigate("edit_food/${entry.day}/${entry.id}") { launchSingleTop = true }
            },
            onBack = { navController.popBackStack(FOOD_DIARY, inclusive = true) },
        )
    }
    composable(FOOD_SEARCH) { screen ->
        FoodSearchScreen(
            onChoose = { key ->
                val day = screen.text(ARG_DAY)
                val meal = screen.text(ARG_MEAL)
                navController.navigate("add_food/$day/$meal?$ARG_FOOD=${Uri.encode(key)}") {
                    launchSingleTop = true
                }
            },
            onBack = { navController.popBackStack(FOOD_SEARCH, inclusive = true) },
        )
    }
    composable(ADD_FOOD, listOf(navArgument(ARG_FOOD) { type = NavType.StringType })) {
        FoodAmountScreen(
            onBack = { navController.popBackStack(ADD_FOOD, inclusive = true) },
            // Skips the search, back to where the user started.
            onDone = { navController.popBackStack(FOOD_SEARCH, inclusive = true) },
        )
    }
    composable(EDIT_FOOD) {
        val close: () -> Unit = { navController.popBackStack(EDIT_FOOD, inclusive = true) }
        FoodAmountScreen(onBack = close, onDone = close)
    }
}

private fun NavBackStackEntry.text(name: String): String = arguments?.getString(name).orEmpty()
