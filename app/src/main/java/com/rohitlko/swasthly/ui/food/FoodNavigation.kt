package com.rohitlko.swasthly.ui.food

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import java.time.LocalDate

const val FOOD_DIARY = "food_diary"
internal const val ARG_DAY = "day"
internal const val ARG_MEAL = "meal"
internal const val ARG_FOOD = "food"
internal const val ARG_ENTRY = "entry"
internal const val ARG_ID = "id"
internal const val ARG_TARGET = "target"
internal const val ARG_PORTION = "portion"
internal const val ARG_QUANTITY = "quantity"
internal const val ARG_INDEX = "index"
internal const val ARG_BARCODE = "barcode"
internal const val TARGET_DISH = "dish"
internal const val TARGET_MEAL = "saved_meal"
private const val FOOD_SEARCH = "food_search/{$ARG_DAY}/{$ARG_MEAL}"
private const val ADD_FOOD = "add_food/{$ARG_DAY}/{$ARG_MEAL}?$ARG_FOOD={$ARG_FOOD}"
private const val EDIT_FOOD = "edit_food/{$ARG_DAY}/{$ARG_ENTRY}"
private const val MY_FOOD = "my_food"
private const val NUTRITION = "nutrition/{$ARG_DAY}"
private const val DISH_EDITOR = "dish?$ARG_ID={$ARG_ID}"
private const val MEAL_EDITOR = "saved_meal?$ARG_ID={$ARG_ID}&$ARG_DAY={$ARG_DAY}&$ARG_MEAL={$ARG_MEAL}"
private const val PRODUCT_EDITOR = "product/{$ARG_BARCODE}"
private const val PICK_FOOD = "pick_food/{$ARG_TARGET}"
private const val PICK_AMOUNT = "pick_amount/{$ARG_TARGET}?$ARG_FOOD={$ARG_FOOD}" +
    "&$ARG_PORTION={$ARG_PORTION}&$ARG_QUANTITY={$ARG_QUANTITY}&$ARG_INDEX={$ARG_INDEX}"

fun NavController.openFoodSearch(day: LocalDate, meal: Meal) = open("food_search/$day/${meal.key}")

fun NavController.openNutrition(day: LocalDate) = open("nutrition/$day")

/** With the search underneath, as if the food had been found there. */
fun NavController.openFood(day: LocalDate, meal: Meal, foodKey: String) {
    openFoodSearch(day, meal)
    open("add_food/$day/${meal.key}?$ARG_FOOD=${Uri.encode(foodKey)}")
}

private fun NavController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavController.close(route: String) {
    popBackStack(route, inclusive = true)
}

fun NavGraphBuilder.foodScreens(navController: NavController, profile: Profile) {
    composable(FOOD_DIARY) {
        FoodDiaryScreen(
            profile = profile,
            onAddFood = navController::openFoodSearch,
            onEdit = { entry -> navController.open("edit_food/${entry.day}/${entry.id}") },
            onSaveMeal = { day, meal -> navController.open("saved_meal?$ARG_DAY=$day&$ARG_MEAL=${meal.key}") },
            onOpenMyFood = { navController.open(MY_FOOD) },
            onOpenNutrition = navController::openNutrition,
            onBack = null,
        )
    }
    composable(NUTRITION) { NutritionScreen(onBack = { navController.close(NUTRITION) }) }
    composable(FOOD_SEARCH) { screen ->
        FoodSearchScreen(
            onChoose = { key, meal ->
                navController.open("add_food/${screen.text(ARG_DAY)}/${meal.key}?$ARG_FOOD=${Uri.encode(key)}")
            },
            onOpenMyFood = { navController.open(MY_FOOD) },
            onBack = { navController.close(FOOD_SEARCH) },
        )
    }
    composable(ADD_FOOD, listOf(navArgument(ARG_FOOD) { type = NavType.StringType })) {
        FoodAmountScreen(
            onBack = { navController.close(ADD_FOOD) },
            // Skips the search, back to where the user started.
            onDone = { navController.close(FOOD_SEARCH) },
            onEditProduct = { navController.open("product/$it") },
            target = targetOf(profile),
        )
    }
    composable(EDIT_FOOD) {
        FoodAmountScreen(
            onBack = { navController.close(EDIT_FOOD) },
            onDone = { navController.close(EDIT_FOOD) },
            onEditProduct = {},
            target = targetOf(profile),
        )
    }
    myFoodScreens(navController)
}

/** The daily calories, as on the Today screen. */
@Composable
private fun targetOf(profile: Profile): Int = remember(profile) { calculateCaloriePlan(profile, LocalDate.now()).target }

private fun NavGraphBuilder.myFoodScreens(navController: NavController) {
    composable(MY_FOOD) {
        MyFoodScreen(
            onOpenDish = { id -> navController.open(if (id == null) "dish" else "dish?$ARG_ID=$id") },
            onOpenMeal = { id -> navController.open(if (id == null) "saved_meal" else "saved_meal?$ARG_ID=$id") },
            onBack = { navController.close(MY_FOOD) },
        )
    }
    composable(DISH_EDITOR, optional(ARG_ID)) {
        DishEditorScreen(
            onAddIngredient = { navController.open("pick_food/$TARGET_DISH") },
            onEditIngredient = { index, amount -> navController.openAmount(TARGET_DISH, index, amount) },
            onClose = { navController.close(DISH_EDITOR) },
        )
    }
    composable(MEAL_EDITOR, optional(ARG_ID, ARG_DAY, ARG_MEAL)) {
        MealEditorScreen(
            onAddFood = { navController.open("pick_food/$TARGET_MEAL") },
            onEditFood = { index, amount -> navController.openAmount(TARGET_MEAL, index, amount) },
            onClose = { navController.close(MEAL_EDITOR) },
        )
    }
    composable(PRODUCT_EDITOR) {
        ProductEditorScreen(onClose = { navController.close(PRODUCT_EDITOR) })
    }
    composable(PICK_FOOD) { screen ->
        FoodSearchScreen(
            onChoose = { key, _ ->
                navController.open("pick_amount/${screen.text(ARG_TARGET)}?$ARG_FOOD=${Uri.encode(key)}")
            },
            onOpenMyFood = {},
            onBack = { navController.close(PICK_FOOD) },
        )
    }
    composable(
        PICK_AMOUNT,
        optional(ARG_FOOD, ARG_PORTION, ARG_QUANTITY, ARG_INDEX),
    ) { screen ->
        val target = screen.text(ARG_TARGET)
        val editor = editorFor(target, screen, navController)
        FoodAmountScreen(
            onBack = { navController.close(PICK_AMOUNT) },
            onDone = { picked ->
                picked?.let { editor.onPicked(it, screen.arguments?.getString(ARG_INDEX)?.toIntOrNull()) }
                navController.popBackStack(
                    if (target == TARGET_DISH) DISH_EDITOR else MEAL_EDITOR,
                    inclusive = false,
                )
            },
            onEditProduct = { navController.open("product/$it") },
        )
    }
}

/** The dish or saved meal waiting underneath, so the picked food can be handed over. */
@Composable
private fun editorFor(target: String, screen: NavBackStackEntry, navController: NavController): FoodPicking {
    val owner = remember(screen) {
        navController.getBackStackEntry(if (target == TARGET_DISH) DISH_EDITOR else MEAL_EDITOR)
    }
    return if (target == TARGET_DISH) {
        hiltViewModel<DishEditorViewModel>(owner)
    } else {
        hiltViewModel<MealEditorViewModel>(owner)
    }
}

private fun NavController.openAmount(target: String, index: Int, amount: FoodAmount) = open(
    "pick_amount/$target?$ARG_FOOD=${Uri.encode(amount.foodKey)}" +
        amount.portion?.let { "&$ARG_PORTION=${Uri.encode(it)}" }.orEmpty() +
        "&$ARG_QUANTITY=${formatQuantity(amount.quantity)}&$ARG_INDEX=$index",
)

private fun optional(vararg names: String) = names.map { name ->
    navArgument(name) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    }
}

private fun NavBackStackEntry.text(name: String): String = arguments?.getString(name).orEmpty()
