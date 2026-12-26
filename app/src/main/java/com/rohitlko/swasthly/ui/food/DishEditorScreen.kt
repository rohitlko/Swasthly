package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_INGREDIENTS
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.SpacedCard

@Composable
fun DishEditorScreen(
    onAddIngredient: () -> Unit,
    onEditIngredient: (Int, FoodAmount) -> Unit,
    onClose: () -> Unit,
    viewModel: DishEditorViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    DishEditorContent(
        state = state,
        onChange = viewModel::onChange,
        onAddIngredient = onAddIngredient,
        onEditIngredient = onEditIngredient,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = askBeforeLeaving(state.hasChanges, onClose),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DishEditorContent(
    state: DishEditorState,
    onChange: (DishForm) -> Unit,
    onAddIngredient: () -> Unit,
    onEditIngredient: (Int, FoodAmount) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(stringResource(if (state.isEditing) R.string.dish_edit else R.string.dish_new), onBack, scrolls = true) {
        if (state.isLoading || state.hasFailed) {
            FoodNotShown(state.isLoading)
        } else {
            val form = state.form
            val errors = state.errors
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PictureButton(form.name, form.picture) { onChange(form.copy(picture = it)) }
                Box(Modifier.weight(1f)) {
                    NameField(form.name, { onChange(form.copy(name = it)) }, errors.name)
                }
            }
            FormError(errors.name)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = form.usesIngredients,
                    onClick = { onChange(form.copy(usesIngredients = true)) },
                    label = { Text(stringResource(R.string.dish_from_ingredients)) },
                )
                FilterChip(
                    selected = !form.usesIngredients,
                    onClick = { onChange(form.copy(usesIngredients = false)) },
                    label = { Text(stringResource(R.string.dish_type_numbers)) },
                )
            }
            if (form.usesIngredients) {
                Ingredients(form, errors, onChange, onAddIngredient, onEditIngredient)
            } else {
                TypedNumbers(form, errors, onChange)
            }
            FormError(errors.save)
            SubmitButton(R.string.profile_save, isLoading = state.isSaving, onClick = onSave)
            if (state.isEditing) {
                DeleteButton(
                    name = form.name,
                    enabled = !state.isSaving,
                    onDelete = onDelete,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun Ingredients(
    form: DishForm,
    errors: DishErrors,
    onChange: (DishForm) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Int, FoodAmount) -> Unit,
) {
    SpacedCard {
        CardTitle(R.string.dish_ingredients)
        FoodAmountList(
            foods = form.ingredients,
            onEdit = onEdit,
            onRemove = { index ->
                onChange(form.copy(ingredients = form.ingredients.filterIndexed { i, _ -> i != index }))
            },
        )
        FilledTonalButton(onClick = onAdd, enabled = form.ingredients.size < MAX_INGREDIENTS) {
            Text(stringResource(R.string.dish_add_ingredient))
        }
        FormError(errors.ingredients)
    }
    NumberField(
        value = form.servings,
        onChange = { onChange(form.copy(servings = it)) },
        label = R.string.dish_servings,
        isError = errors.servings != null,
    )
    FormError(errors.servings)
    NumberField(
        value = form.cookedGrams,
        onChange = { onChange(form.copy(cookedGrams = it)) },
        label = R.string.dish_cooked_weight,
        isError = errors.weight != null,
    )
    FormError(errors.weight)
    Text(stringResource(R.string.dish_cooked_weight_help), style = MaterialTheme.typography.bodySmall)
    val perServing = form.perServing
    if (form.ingredients.isNotEmpty() && perServing != null) {
        AppCard(isHighlighted = true) {
            Column(Modifier.padding(16.dp)) {
                CardTitle(R.string.dish_one_serving)
                NutrientsSummary(perServing)
            }
        }
    }
}

@Composable
private fun TypedNumbers(form: DishForm, errors: DishErrors, onChange: (DishForm) -> Unit) = SpacedCard {
    val hasError = errors.numbers != null
    CardTitle(R.string.dish_one_serving)
    NumberField(form.calories, { onChange(form.copy(calories = it)) }, R.string.dish_calories, hasError)
    NumberField(form.protein, { onChange(form.copy(protein = it)) }, R.string.dish_protein, hasError)
    NumberField(form.carbs, { onChange(form.copy(carbs = it)) }, R.string.dish_carbs, hasError)
    NumberField(form.fat, { onChange(form.copy(fat = it)) }, R.string.dish_fat, hasError)
    FormError(errors.numbers)
    NumberField(
        value = form.servingGrams,
        onChange = { onChange(form.copy(servingGrams = it)) },
        label = R.string.dish_serving_weight,
        isError = errors.weight != null,
    )
    FormError(errors.weight)
}
