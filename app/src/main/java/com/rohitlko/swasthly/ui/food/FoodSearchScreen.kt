package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.barcodeKey
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.EmptyNote
import kotlin.math.roundToInt

@Composable
fun FoodSearchScreen(
    onChoose: (foodKey: String) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
    viewModel: FoodSearchViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }
    val context = LocalContext.current
    var scanError by remember { mutableStateOf<Int?>(null) }
    FoodSearchContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onChoose = onChoose,
        onAddMeal = viewModel::addMeal,
        onOpenMyFood = onOpenMyFood,
        onBack = onBack,
        onScan = {
            scanError = null
            scanBarcode(context, { onChoose(barcodeKey(it)) }, { scanError = it })
        },
        scanError = scanError,
    )
}

@Composable
fun FoodSearchContent(
    state: FoodSearchState,
    onQueryChange: (String) -> Unit,
    onChoose: (foodKey: String) -> Unit,
    onAddMeal: (SavedMeal) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
    onScan: () -> Unit,
    @StringRes scanError: Int?,
) {
    FoodPage(
        title = stringResource(R.string.food_add),
        onBack = onBack,
        scrolls = false,
        actions = {
            if (state.isLogging) TextButton(onOpenMyFood) { Text(stringResource(R.string.my_food_short)) }
        },
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onQueryChange(it.take(60)) },
            label = { Text(stringResource(R.string.food_search_label)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            shape = CardShape,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.product_scan))
        }
        FormError(scanError)
        FormError(state.addError)
        // New results start at the top, but coming back from a food keeps the place.
        val listState = rememberSaveable(state.results, saver = LazyListState.Saver) { LazyListState() }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.query.isBlank()) {
                title(R.string.saved_meals, state.meals)
                items(state.meals) { SavedMealRow(it, !state.isAddingMeal, onAddMeal) }
                title(R.string.food_recent, state.recent)
                items(state.recent) { FoodRow(it, onChoose) }
                title(R.string.my_dishes, state.dishes)
                items(state.dishes) { FoodRow(it, onChoose) }
            } else if (state.barcode != null) {
                item {
                    ChoiceRow(
                        stringResource(R.string.product_barcode, state.barcode),
                        stringResource(R.string.product_look_up),
                    ) { onChoose(barcodeKey(state.barcode)) }
                }
            } else {
                items(state.meals) { SavedMealRow(it, !state.isAddingMeal, onAddMeal) }
                items(state.dishes) { FoodRow(it, onChoose) }
                items(state.results.orEmpty()) { FoodRow(it, onChoose) }
                if (state.results?.isEmpty() == true && state.meals.isEmpty() && state.dishes.isEmpty()) {
                    val isNumber = state.query.count { it.isDigit() } >= 8
                    item {
                        val text = if (isNumber) R.string.product_bad_number else R.string.food_no_results
                        EmptyNote(R.drawable.ic_search, stringResource(text))
                    }
                }
            }
        }
        Text(
            stringResource(R.string.food_source),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.title(@StringRes text: Int, foods: List<Any>) {
    if (foods.isEmpty()) return
    item {
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun FoodRow(food: FoodChoice, onChoose: (foodKey: String) -> Unit) {
    val details = if (food.isDish) R.string.my_dish_per_serving else R.string.food_per_100
    ChoiceRow(food.name, stringResource(details, food.calories.roundToInt())) { onChoose(food.key) }
}

@Composable
private fun SavedMealRow(meal: SavedMeal, enabled: Boolean, onAdd: (SavedMeal) -> Unit) =
    ChoiceRow(meal.name, stringResource(R.string.meal_tap_to_add, mealText(meal)), enabled) { onAdd(meal) }

@Composable
private fun ChoiceRow(name: String, details: String, enabled: Boolean = true, onClick: () -> Unit) {
    AppCard(onClick = onClick, enabled = enabled) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(name)
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
