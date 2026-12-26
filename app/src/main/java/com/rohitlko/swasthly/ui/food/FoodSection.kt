package com.rohitlko.swasthly.ui.food

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.components.countingTo
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.roundToInt

/** Today's meals, shown on Home. */
@Composable
fun MealsSection(
    onAddFood: (LocalDate, Meal) -> Unit,
    onOpenDiary: () -> Unit,
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TodaysMeals(state, onAddFood = { onAddFood(state.today, it) }, onOpenDiary)
}

@Composable
fun TodaysMeals(state: DiaryState, onAddFood: (Meal) -> Unit, onOpenDiary: () -> Unit) = Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CardTitle(
            R.string.home_meals,
            Modifier
                .weight(1f)
                .padding(start = 4.dp),
        )
        TextButton(onOpenDiary) {
            Text(stringResource(R.string.home_view_all))
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.size(20.dp))
        }
    }
    val entries = state.entries
    if (entries == null) {
        FoodNotShown(state.isLoading)
        return@Column
    }
    Meal.entries.forEach { meal ->
        val foods = entries.filter { it.meal == meal }
        if (foods.isEmpty()) EmptyMeal(meal) { onAddFood(meal) }
        else MealCard(meal, foods, state.pictures, { onAddFood(meal) }, onOpenDiary)
    }
}

@Composable
private fun MealCard(
    meal: Meal,
    foods: List<FoodEntry>,
    pictures: Map<String, String>,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
) = AppCard(onClick = onOpen) {
    val name = stringResource(meal.text())
    Row(
        Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Large text needs the room.
        val most = if (LocalDensity.current.fontScale > 1.2f) 1 else 3
        val shown = foods.map { pictureOf(it.name, it.foodKey, pictures[it.foodKey]) }.distinct().take(most)
        Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
            shown.forEach { picture ->
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(2.dp),
                ) { FoodImage(picture, if (shown.size == 1) 60.dp else 46.dp) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.food_calories, countingTo(foods.sumOf { it.nutrients.calories }.roundToInt())),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                // "Rice, white, cooked" is just "Rice" here.
                foods.map { it.name.substringBefore(',') }.distinct().joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconAction(R.drawable.ic_add, stringResource(R.string.food_add_to, name), onAdd)
    }
}

/** A slim line, so a new day isn't a page of empty cards. */
@Composable
private fun EmptyMeal(meal: Meal, onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(1.dp, scheme.outlineVariant, CardShape)
            .clickable(role = Role.Button, onClick = onAdd)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIcon(meal.icon(), size = 32.dp)
        Text(
            stringResource(R.string.food_add_to, stringResource(meal.text())),
            Modifier.weight(1f),
            color = scheme.onSurfaceVariant,
        )
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = scheme.primary)
    }
}

@Composable
internal fun NutrientsSummary(nutrients: Nutrients) {
    Text(
        text = stringResource(R.string.food_calories, nutrients.calories.roundToInt()),
        style = MaterialTheme.typography.headlineMedium,
    )
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        listOf(
            R.string.macro_protein to nutrients.protein,
            R.string.macro_carbs to nutrients.carbs,
            R.string.macro_fat to nutrients.fat,
        ).forEach { (name, grams) ->
            // Read out as one item.
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    stringResource(R.string.macro_grams, grams.roundToInt()),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(name), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun FoodNotShown(isLoading: Boolean) {
    if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else FormError(R.string.food_error_load)
}

@DrawableRes
internal fun Meal.icon(): Int = when (this) {
    Meal.Breakfast -> R.drawable.ic_breakfast
    Meal.Lunch -> R.drawable.ic_lunch
    Meal.Dinner -> R.drawable.ic_dinner
    Meal.Snack -> R.drawable.ic_snack
}

@StringRes
internal fun Meal.text(): Int = when (this) {
    Meal.Breakfast -> R.string.meal_breakfast
    Meal.Lunch -> R.string.meal_lunch
    Meal.Dinner -> R.string.meal_dinner
    Meal.Snack -> R.string.meal_snack
}
