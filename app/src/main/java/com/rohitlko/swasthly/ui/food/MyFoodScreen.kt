package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.domain.FoodPicture
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.EmptyNote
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
    FoodPage(stringResource(R.string.my_food_title), onBack, scrolls = true) {
        val dishes = state.dishes
        val meals = state.meals
        if (dishes == null || meals == null) {
            FoodNotShown(state.isLoading)
        } else {
            Section(R.string.my_dishes, R.string.my_dishes_empty, dishes.isEmpty(), R.string.dish_new, { onOpenDish(null) }) {
                dishes.forEach { dish ->
                    val calories = dish.perServing.calories.roundToInt()
                    val picture = pictureOf(dish.name, dish.key, dish.picture)
                    MyFoodRow(picture, dish.name, stringResource(R.string.my_dish_per_serving, calories)) { onOpenDish(dish.id) }
                }
            }
            Section(R.string.saved_meals, R.string.saved_meals_empty, meals.isEmpty(), R.string.meal_new, { onOpenMeal(null) }) {
                val pictures = dishes.pictures()
                meals.forEach { meal -> MyFoodRow(pictureOf(meal, pictures), meal.name, mealText(meal)) { onOpenMeal(meal.id) } }
            }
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
    AppCard {
        Column(Modifier.padding(16.dp)) {
            CardTitle(title)
            if (isEmpty) EmptyNote(R.drawable.ic_lunch, stringResource(emptyText))
            rows()
            FilledTonalButton(onClick = onNew) { Text(stringResource(newText)) }
        }
    }
}

@Composable
private fun MyFoodRow(picture: FoodPicture, name: String, details: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodImage(picture)
        Column(Modifier.weight(1f)) {
            Text(name)
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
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
