package com.rohitlko.swasthly.ui.food

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_INGREDIENTS
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.SlidingSwitch
import com.rohitlko.swasthly.ui.components.SpacedCard
import com.rohitlko.swasthly.ui.components.Stepper
import com.rohitlko.swasthly.ui.components.isTyping
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.progress.Muted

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
    val title = stringResource(if (state.isEditing) R.string.dish_edit else R.string.dish_new)
    if (state.isLoading || state.hasFailed) {
        FoodPage(title, onBack, scrolls = true) { FoodNotShown(state.isLoading) }
        return
    }
    val form = state.form
    val errors = state.errors
    var removed by remember { mutableStateOf<RemovedFood?>(null) }
    var tries by remember { mutableIntStateOf(0) }
    EditorPage(
        title = title,
        isSaving = state.isSaving,
        saveError = errors.save,
        removed = removed,
        onUndo = {
            removed?.let { onChange(form.copy(ingredients = form.ingredients.withRestored(it.food, it.index))) }
            removed = null
        },
        onUndoOver = { removed = null },
        onSave = {
            tries++
            onSave()
        },
        onBack = onBack,
    ) {
        Entering(0) { Look(form, errors, tries, onChange) }
        Entering(1) {
            val perServing = if (form.usesIngredients) form.perServing else form.typed
            TotalCard(
                title = if (perServing == null) R.string.dish_whole else R.string.dish_one_serving,
                nutrients = perServing ?: form.total,
                note = stringResource(R.string.dish_whole_help).takeIf { perServing == null && form.ingredients.isNotEmpty() },
            )
        }
        Entering(2) {
            SlidingSwitch(
                options = listOf(stringResource(R.string.dish_from_ingredients), stringResource(R.string.dish_type_numbers)),
                selected = if (form.usesIngredients) 0 else 1,
                onSelect = { onChange(form.copy(usesIngredients = it == 0)) },
            )
        }
        Entering(3) {
            AnimatedContent(
                targetState = form.usesIngredients,
                transitionSpec = { slideInTime(isLater = !targetState) },
                label = "way",
            ) { usesIngredients ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (usesIngredients) {
                        Ingredients(form, errors, tries, onAddIngredient, onEditIngredient) { index ->
                            removed = RemovedFood(index, form.ingredients[index])
                            onChange(form.copy(ingredients = form.ingredients.filterIndexed { i, _ -> i != index }))
                        }
                        Servings(form, errors, tries, onChange)
                        CookedWeight(form, errors, tries, onChange)
                    } else {
                        TypedNumbers(form, errors, tries, onChange)
                    }
                }
            }
        }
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

/** The picture and the name. The picture makes room while someone types. */
@Composable
private fun Look(form: DishForm, errors: DishErrors, tries: Int, onChange: (DishForm) -> Unit) = Column(
    Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val size by animateDpAsState(if (isTyping()) 64.dp else 128.dp, tween(300), label = "picture")
    PictureButton(form.name, form.picture, size) { onChange(form.copy(picture = it)) }
    Column(Modifier.pointsOut(errors.name != null, isFirst = errors.name != null, tries)) {
        NameField(form.name, { onChange(form.copy(name = it)) }, errors.name)
        FormError(errors.name)
    }
}

@Composable
private fun Ingredients(
    form: DishForm,
    errors: DishErrors,
    tries: Int,
    onAdd: () -> Unit,
    onEdit: (Int, FoodAmount) -> Unit,
    onRemove: (Int) -> Unit,
) = SpacedCard(Modifier.pointsOut(errors.ingredients != null, isFirst = errors.ingredients != null && errors.name == null, tries)) {
    CardTitle(R.string.dish_ingredients)
    FoodAmountList(form.ingredients, onEdit = onEdit, onRemove = onRemove)
    FilledTonalButton(onAdd, Modifier.fillMaxWidth(), enabled = form.ingredients.size < MAX_INGREDIENTS) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
        Text(stringResource(R.string.dish_add_ingredient), Modifier.padding(start = 8.dp))
    }
    FormError(errors.ingredients)
}

@Composable
private fun Servings(form: DishForm, errors: DishErrors, tries: Int, onChange: (DishForm) -> Unit) = SpacedCard(
    Modifier.pointsOut(
        errors.servings != null, isFirst = errors.servings != null && errors.name == null && errors.ingredients == null, tries,
    ),
) {
    CardTitle(R.string.dish_servings)
    Stepper(stringResource(R.string.dish_servings_short), form.servings, step = 1.0, lowest = 1.0) { onChange(form.copy(servings = it)) }
    FormError(errors.servings)
}

/** Folded, because most people don't weigh the pot. */
@Composable
private fun CookedWeight(form: DishForm, errors: DishErrors, tries: Int, onChange: (DishForm) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(form.cookedGrams.isNotBlank()) }
    LaunchedEffect(errors.weight) { if (errors.weight != null) isOpen = true }
    val isFirst = errors.weight != null && errors.name == null && errors.ingredients == null && errors.servings == null
    val state = stringResource(if (isOpen) R.string.food_unfolded else R.string.food_folded)
    AppCard(Modifier.pointsOut(errors.weight != null, isFirst, tries)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isOpen = !isOpen }
                .semantics { stateDescription = state }
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_scale), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            CardTitle(R.string.dish_cooked_title, Modifier.weight(1f))
            if (!isOpen && form.cookedGrams.isNotBlank()) Muted(stringResource(R.string.food_grams_amount, form.cookedGrams))
            val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "turn")
            Icon(painterResource(R.drawable.ic_arrow_down), contentDescription = null, Modifier.rotate(turn))
        }
        AnimatedVisibility(isOpen) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Muted(stringResource(R.string.dish_cooked_weight_help))
                NumberField(
                    form.cookedGrams, { onChange(form.copy(cookedGrams = it)) }, R.string.dish_cooked_weight, isError = errors.weight != null,
                )
                FormError(errors.weight)
            }
        }
    }
}

@Composable
private fun TypedNumbers(form: DishForm, errors: DishErrors, tries: Int, onChange: (DishForm) -> Unit) = SpacedCard {
    val hasError = errors.numbers != null
    CardTitle(R.string.dish_one_serving)
    Column(
        Modifier.pointsOut(hasError, isFirst = hasError && errors.name == null, tries),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NumberField(form.calories, { onChange(form.copy(calories = it)) }, R.string.dish_calories, hasError)
        NumberField(form.protein, { onChange(form.copy(protein = it)) }, R.string.dish_protein, hasError)
        NumberField(form.carbs, { onChange(form.copy(carbs = it)) }, R.string.dish_carbs, hasError)
        NumberField(form.fat, { onChange(form.copy(fat = it)) }, R.string.dish_fat, hasError)
        FormError(errors.numbers)
    }
    Column(Modifier.pointsOut(errors.weight != null, isFirst = errors.weight != null && errors.name == null && !hasError, tries)) {
        NumberField(
            form.servingGrams, { onChange(form.copy(servingGrams = it)) }, R.string.dish_serving_weight, isError = errors.weight != null,
        )
        FormError(errors.weight)
    }
}
