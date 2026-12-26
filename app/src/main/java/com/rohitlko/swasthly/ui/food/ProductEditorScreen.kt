package com.rohitlko.swasthly.ui.food

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.MAX_PRODUCT_NAME
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.SpacedCard

@Composable
fun ProductEditorScreen(onClose: () -> Unit, viewModel: ProductEditorViewModel = hiltViewModel()) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    ProductEditorContent(
        state = state,
        onChange = viewModel::onChange,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = askBeforeLeaving(state.hasChanges, onClose),
    )
}

@Composable
fun ProductEditorContent(
    state: ProductEditorState,
    onChange: (ProductForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(stringResource(R.string.product_title), onBack, scrolls = true) {
        if (state.isLoading) {
            FoodNotShown(isLoading = true)
        } else {
            val form = state.form
            val hasError = state.numbersError != null
            NameField(form.name, { onChange(form.copy(name = it)) }, state.nameError, MAX_PRODUCT_NAME)
            FormError(state.nameError)
            SpacedCard {
                CardTitle(R.string.product_per_100)
                Text(stringResource(R.string.product_help), style = MaterialTheme.typography.bodySmall)
                NumberField(form.calories, { onChange(form.copy(calories = it)) }, R.string.product_calories, hasError)
                NumberField(form.protein, { onChange(form.copy(protein = it)) }, R.string.product_protein, hasError)
                NumberField(form.carbs, { onChange(form.copy(carbs = it)) }, R.string.product_carbs, hasError)
                NumberField(form.fat, { onChange(form.copy(fat = it)) }, R.string.product_fat, hasError)
                PACKET_NUTRIENTS.forEach { nutrient ->
                    NumberField(
                        value = form.more[nutrient].orEmpty(),
                        onChange = { onChange(form.copy(more = form.more + (nutrient to it))) },
                        label = stringResource(R.string.product_optional, stringResource(nutrient.text())),
                        isError = hasError,
                    )
                }
                FormError(state.numbersError)
            }
            val hasWeightError = state.weightError != null
            NumberField(
                value = form.servingGrams,
                onChange = { onChange(form.copy(servingGrams = it)) },
                label = R.string.dish_serving_weight,
                isError = hasWeightError,
            )
            NumberField(
                value = form.packGrams,
                onChange = { onChange(form.copy(packGrams = it)) },
                label = R.string.product_pack_weight,
                isError = hasWeightError,
            )
            FormError(state.weightError)
            FormError(state.saveError)
            SubmitButton(R.string.profile_save, isLoading = state.isSaving, onClick = onSave)
            if (state.isOwn) {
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
