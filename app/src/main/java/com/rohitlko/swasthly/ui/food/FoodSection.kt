package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.IconAction
import java.time.LocalDate
import kotlin.math.roundToInt

/** Today's food, shown on Home. */
@Composable
fun FoodSection(
    onAddFood: (LocalDate, Meal) -> Unit,
    onOpenDiary: () -> Unit,
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    FoodCard(state, onAddFood = { onAddFood(state.today, it) }, onOpenDiary)
}

@Composable
fun FoodCard(state: DiaryState, onAddFood: (Meal) -> Unit, onOpenDiary: () -> Unit) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CardTitle(R.string.food_today_title, Modifier.padding(bottom = 8.dp))
            if (state.entries == null) {
                FoodNotShown(state.isLoading)
            } else {
                Meal.entries.forEach { meal ->
                    val calories = state.entries.filter { it.meal == meal }.sumOf { it.nutrients.calories }
                    MealRow(stringResource(meal.text()), calories.roundToInt()) { onAddFood(meal) }
                }
            }
            TextButton(onClick = onOpenDiary) { Text(stringResource(R.string.food_diary)) }
        }
    }
}

@Composable
private fun MealRow(name: String, calories: Int, onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f))
        Text(
            text = stringResource(R.string.food_calories, calories),
            color = MaterialTheme.colorScheme.run { if (calories == 0) onSurfaceVariant else onSurface },
        )
        IconAction(R.drawable.ic_add, stringResource(R.string.food_add_to, name), onAdd)
    }
}

@Composable
internal fun NutrientsSummary(nutrients: Nutrients) {
    Text(
        text = stringResource(R.string.food_calories, nutrients.calories.roundToInt()),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(
        text = stringResource(
            R.string.food_macros,
            nutrients.protein.roundToInt(),
            nutrients.carbs.roundToInt(),
            nutrients.fat.roundToInt(),
        ),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun FoodNotShown(isLoading: Boolean) {
    if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else FormError(R.string.food_error_load)
}

@StringRes
internal fun Meal.text(): Int = when (this) {
    Meal.Breakfast -> R.string.meal_breakfast
    Meal.Lunch -> R.string.meal_lunch
    Meal.Dinner -> R.string.meal_dinner
    Meal.Snack -> R.string.meal_snack
}
