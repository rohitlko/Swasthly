package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_MEAL_ITEMS
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.SpacedCard
import kotlinx.coroutines.flow.map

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
        onRestoreFood = viewModel::restore,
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
    onRestoreFood: (FoodAmount, Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    val title = stringResource(if (state.isEditing) R.string.meal_edit else R.string.meal_new)
    if (state.isLoading || state.hasFailed) {
        FoodPage(title, onBack, scrolls = true) { FoodNotShown(state.isLoading) }
        return
    }
    var removed by remember { mutableStateOf<RemovedFood?>(null) }
    var tries by remember { mutableIntStateOf(0) }
    EditorPage(
        title = title,
        isSaving = state.isSaving,
        saveError = state.saveError,
        removed = removed,
        onUndo = {
            removed?.let { onRestoreFood(it.food, it.index) }
            removed = null
        },
        onUndoOver = { removed = null },
        onSave = {
            tries++
            onSave()
        },
        onBack = onBack,
    ) {
        Entering(0) {
            Column(Modifier.pointsOut(state.nameError != null, isFirst = state.nameError != null, tries)) {
                NameField(state.name, onNameChange, state.nameError)
                FormError(state.nameError)
            }
        }
        Entering(1) { TotalCard(R.string.meal_whole, state.items.map { it.nutrients }.total()) }
        Entering(2) {
            val hasError = state.itemsError != null
            SpacedCard(Modifier.pointsOut(hasError, isFirst = hasError && state.nameError == null, tries)) {
                CardTitle(R.string.meal_foods)
                FoodAmountList(state.items, state.pictures, onEditFood) { index ->
                    removed = RemovedFood(index, state.items[index])
                    onRemoveFood(index)
                }
                FilledTonalButton(onAddFood, Modifier.fillMaxWidth(), enabled = state.items.size < MAX_MEAL_ITEMS) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
                    Text(stringResource(R.string.food_add), Modifier.padding(start = 8.dp))
                }
                FormError(state.itemsError)
            }
        }
        if (state.isEditing) {
            DeleteButton(
                name = state.name,
                enabled = !state.isSaving,
                onDelete = onDelete,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
