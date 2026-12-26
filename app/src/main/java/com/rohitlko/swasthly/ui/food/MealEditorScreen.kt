package com.rohitlko.swasthly.ui.food

import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_MEAL_ITEMS
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton

@Composable
fun MealEditorScreen(
    onAddFood: () -> Unit,
    onEditFood: (Int, FoodAmount) -> Unit,
    onClose: () -> Unit,
    viewModel: MealEditorViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    MealEditorContent(
        state = state,
        onNameChange = viewModel::onNameChange,
        onAddFood = onAddFood,
        onEditFood = onEditFood,
        onRemoveFood = viewModel::remove,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = askBeforeLeaving(state.hasChanges, onClose),
    )
}

@Composable
fun MealEditorContent(
    state: MealEditorState,
    onNameChange: (String) -> Unit,
    onAddFood: () -> Unit,
    onEditFood: (Int, FoodAmount) -> Unit,
    onRemoveFood: (Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(scrolls = true) {
        Text(
            text = stringResource(if (state.isEditing) R.string.meal_edit else R.string.meal_new),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (state.isLoading || state.hasFailed) {
            FoodNotShown(state.isLoading)
        } else {
            NameField(state.name, onNameChange, state.nameError)
            FormError(state.nameError)
            NutrientsSummary(state.items.map { it.nutrients }.total())
            FoodAmountList(state.items, onEditFood, onRemoveFood)
            FilledTonalButton(onClick = onAddFood, enabled = state.items.size < MAX_MEAL_ITEMS) {
                Text(stringResource(R.string.food_add))
            }
            FormError(state.itemsError)
            FormError(state.saveError)
            SubmitButton(R.string.profile_save, isLoading = state.isSaving, onClick = onSave)
            if (state.isEditing) {
                DeleteButton(
                    name = state.name,
                    enabled = !state.isSaving,
                    onDelete = onDelete,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.profile_back))
        }
    }
}
