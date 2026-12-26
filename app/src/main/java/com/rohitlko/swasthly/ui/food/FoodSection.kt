package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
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
    FoodCard(state, onAddFood = { onAddFood(state.today, viewModel.suggestedMeal()) }, onOpenDiary)
}

@Composable
fun FoodCard(state: DiaryState, onAddFood: () -> Unit, onOpenDiary: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.food_today_title), style = MaterialTheme.typography.titleMedium)
            if (state.entries == null) FoodNotShown(state.isLoading) else NutrientsSummary(state.total)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onAddFood) { Text(stringResource(R.string.food_add)) }
                TextButton(onClick = onOpenDiary) { Text(stringResource(R.string.food_diary)) }
            }
        }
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
