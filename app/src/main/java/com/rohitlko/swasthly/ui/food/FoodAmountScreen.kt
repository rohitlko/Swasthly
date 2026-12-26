package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.data.food.openFoodFactsPage
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard

@Composable
fun FoodAmountScreen(
    onBack: () -> Unit,
    onDone: (picked: FoodAmount?) -> Unit,
    onEditProduct: (barcode: String) -> Unit,
    viewModel: FoodAmountViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onDone(state.picked) }
    FoodAmountContent(
        state = state,
        onPortionChange = viewModel::onPortionChange,
        onQuantityChange = viewModel::onQuantityChange,
        onMealChange = viewModel::onMealChange,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onEditProduct = { state.barcode?.let(onEditProduct) },
        onRetry = viewModel::retry,
        onBack = onBack,
    )
}

@Composable
fun FoodAmountContent(
    state: FoodAmountState,
    onPortionChange: (Portion?) -> Unit,
    onQuantityChange: (String) -> Unit,
    onMealChange: (Meal) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onEditProduct: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val title = if (state.isEditing) R.string.food_diary else R.string.food_add
    FoodPage(stringResource(title), onBack, scrolls = true) {
        val food = state.food
        if (food == null && state.productProblem != null) {
            ProductMissing(state, onEditProduct, onRetry)
        } else if (food == null) {
            FoodNotShown(isLoading = !state.hasFailed)
        } else {
            Text(food.name, style = MaterialTheme.typography.headlineSmall)
            AppCard(isHighlighted = true) {
                Column(Modifier.padding(16.dp)) { NutrientsSummary(state.nutrients ?: Nutrients.Zero) }
            }
            if (state.barcode != null) ProductSource(state.barcode, state.isFromOpenFoodFacts, onEditProduct)

            Text(stringResource(R.string.food_how_much), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = state.quantity,
                onValueChange = { onQuantityChange(it.take(7)) },
                label = {
                    Text(
                        stringResource(
                            if (state.portion == null) R.string.food_grams else R.string.food_quantity,
                        ),
                    )
                },
                isError = state.amountError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSave() }),
                modifier = Modifier.fillMaxWidth(),
            )
            FormError(state.amountError)
            AppCard(Modifier.selectableGroup()) {
                food.portions.forEach { portion ->
                    PortionRow(
                        text = portion.grams?.let {
                            stringResource(R.string.food_portion_grams, portion.label, formatQuantity(it))
                        } ?: portion.label,
                        isSelected = portion == state.portion,
                        onSelect = { onPortionChange(portion) },
                    )
                }
                if (food.per100g != null) {
                    PortionRow(
                        text = stringResource(R.string.food_grams_option),
                        isSelected = state.portion == null,
                        onSelect = { onPortionChange(null) },
                    )
                }
            }

            if (state.asksForMeal) MealChoice(state.meal, onMealChange)
            FormError(state.saveError)
            SubmitButton(R.string.profile_save, isLoading = state.isSaving, onClick = onSave)
            if (state.isEditing) {
                TextButton(
                    onClick = onDelete,
                    enabled = !state.isSaving,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.food_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ProductMissing(state: FoodAmountState, onType: () -> Unit, onRetry: () -> Unit) {
    Text(stringResource(R.string.product_barcode, state.barcode.orEmpty()), style = MaterialTheme.typography.titleMedium)
    state.productProblem?.let { Text(stringResource(it)) }
    if (state.canRetry) {
        FilledTonalButton(onClick = onRetry, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.product_retry))
        }
    }
    FilledTonalButton(onClick = onType, modifier = Modifier.align(Alignment.CenterHorizontally)) {
        Text(stringResource(R.string.product_type_numbers))
    }
}

/** Open Food Facts requires the credit and the link. */
@Composable
private fun ProductSource(barcode: String, isFromOpenFoodFacts: Boolean, onCorrect: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    if (isFromOpenFoodFacts) {
        TextButton(
            onClick = {
                try {
                    uriHandler.openUri(openFoodFactsPage(barcode))
                } catch (_: IllegalArgumentException) {
                    // The phone has no browser.
                }
            },
        ) {
            Text(stringResource(R.string.product_source))
        }
    }
    TextButton(onClick = onCorrect) { Text(stringResource(R.string.product_correct)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealChoice(selected: Meal, onChange: (Meal) -> Unit) {
    Text(stringResource(R.string.food_which_meal), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Meal.entries.forEach { meal ->
            FilterChip(
                selected = meal == selected,
                onClick = { onChange(meal) },
                label = { Text(stringResource(meal.text())) },
            )
        }
    }
}

@Composable
private fun PortionRow(text: String, isSelected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Text(text)
    }
}
