package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.SlidingSwitch
import com.rohitlko.swasthly.ui.progress.Muted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
) = FoodPage(stringResource(R.string.my_food_title), onBack, scrolls = false) {
    val dishes = state.dishes
    val meals = state.meals
    if (dishes == null || meals == null) {
        FoodNotShown(state.isLoading)
        return@FoodPage
    }
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    SlidingSwitch(
        options = listOf(stringResource(R.string.my_food_dishes), stringResource(R.string.my_food_meals)),
        selected = pager.currentPage,
        onSelect = { scope.launch { pager.animateScrollToPage(it) } },
        position = { pager.currentPage + pager.currentPageOffsetFraction },
    )
    HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 16.dp) { page ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page == 0) {
                if (dishes.isEmpty()) item { EmptyNote(R.drawable.ic_lunch, stringResource(R.string.my_dishes_empty)) }
                itemsIndexed(dishes, key = { _, dish -> dish.id }) { index, dish ->
                    Box(Modifier.animateItem()) { Entering(index.coerceAtMost(LAST_DELAYED)) { DishCard(dish) { onOpenDish(dish.id) } } }
                }
            } else {
                if (meals.isEmpty()) item { EmptyNote(R.drawable.ic_lunch, stringResource(R.string.saved_meals_empty)) }
                val pictures = dishes.pictures()
                itemsIndexed(meals, key = { _, meal -> meal.id }) { index, meal ->
                    Box(Modifier.animateItem()) { Entering(index.coerceAtMost(LAST_DELAYED)) { MealCard(meal, pictures) { onOpenMeal(meal.id) } } }
                }
            }
        }
    }
    val showsDishes = pager.currentPage == 0
    SubmitButton(if (showsDishes) R.string.dish_new else R.string.meal_new, isLoading = false) {
        if (showsDishes) onOpenDish(null) else onOpenMeal(null)
    }
}

/** Cards further down don't wait longer than this one. */
private const val LAST_DELAYED = 5

@Composable
private fun DishCard(dish: Dish, onClick: () -> Unit) = AppCard(onClick = onClick) {
    val nutrients = dish.perServing
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FoodImage(pictureOf(dish.name, dish.key, dish.picture), 64.dp)
            CardTexts(dish.name, stringResource(R.string.my_dish_per_serving, nutrients.calories.roundToInt()))
        }
        val colors = macroColors()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MacroDot(R.string.macro_protein, nutrients.protein, colors.protein)
            MacroDot(R.string.macro_carbs, nutrients.carbs, colors.carbs)
            MacroDot(R.string.macro_fat, nutrients.fat, colors.fat)
        }
    }
}

@Composable
private fun MacroDot(@StringRes name: Int, grams: Double, color: Color) = Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
    Muted(stringResource(R.string.my_food_macro, stringResource(name), grams.roundToInt()))
}

private const val MOST_PICTURES = 5

@Composable
private fun MealCard(meal: SavedMeal, pictures: Map<String, String>, onClick: () -> Unit) = AppCard(onClick = onClick) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { CardTexts(meal.name, mealText(meal)) }
        val shown = meal.items.map { pictureOf(it.name, it.foodKey, pictures[it.foodKey]) }.distinct()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            shown.take(MOST_PICTURES).forEach { FoodImage(it, 44.dp) }
        }
    }
}

@Composable
private fun RowScope.CardTexts(name: String, details: String) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            details,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Like "3 foods · 540 calories". */
@Composable
internal fun mealText(meal: SavedMeal): String = pluralStringResource(
    R.plurals.meal_summary,
    meal.items.size,
    meal.items.size,
    meal.nutrients.calories.roundToInt(),
)
