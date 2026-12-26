package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.SavedMeal
import kotlin.math.roundToInt

/** An id of null means a new one. */
@Composable
fun MyFoodScreen(
    onOpenDish: (id: String?) -> Unit,
    onOpenMeal: (id: String?) -> Unit,
    onBack: () -> Unit,
    viewModel: MyFoodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MyFoodContent(state, onOpenDish, onOpenMeal, onBack)
}

@Composable
fun MyFoodContent(
    state: MyFoodState,
    onOpenDish: (id: String?) -> Unit,
    onOpenMeal: (id: String?) -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(scrolls = true) {
        Text(stringResource(R.string.my_food_title), style = MaterialTheme.typography.headlineMedium)
        val dishes = state.dishes
        val meals = state.meals
        if (dishes == null || meals == null) {
            FoodNotShown(state.isLoading)
        } else {
            Section(R.string.my_dishes, R.string.my_dishes_empty, dishes.isEmpty(), R.string.dish_new, { onOpenDish(null) }) {
                dishes.forEach { dish ->
                    val calories = dish.perServing.calories.roundToInt()
                    MyFoodRow(dish.name, stringResource(R.string.my_dish_per_serving, calories)) { onOpenDish(dish.id) }
                }
            }
            Section(R.string.saved_meals, R.string.saved_meals_empty, meals.isEmpty(), R.string.meal_new, { onOpenMeal(null) }) {
                meals.forEach { meal -> MyFoodRow(meal.name, mealText(meal)) { onOpenMeal(meal.id) } }
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.profile_back))
        }
    }
}

@Composable
private fun Section(
    @StringRes title: Int,
    @StringRes emptyText: Int,
    isEmpty: Boolean,
    @StringRes newText: Int,
    onNew: () -> Unit,
    rows: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            if (isEmpty) {
                Text(
                    text = stringResource(emptyText),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            rows()
            FilledTonalButton(onClick = onNew) { Text(stringResource(newText)) }
        }
    }
}

@Composable
private fun MyFoodRow(name: String, details: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(name)
        Text(details, style = MaterialTheme.typography.bodySmall)
    }
}

/** Like "3 foods · 540 calories". */
@Composable
internal fun mealText(meal: SavedMeal): String = pluralStringResource(
    R.plurals.meal_summary,
    meal.items.size,
    meal.items.size,
    meal.nutrients.calories.roundToInt(),
)
