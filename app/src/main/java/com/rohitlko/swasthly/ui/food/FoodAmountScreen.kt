package com.rohitlko.swasthly.ui.food

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Food
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.data.food.openFoodFactsPage
import com.rohitlko.swasthly.domain.EatenFood
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.intakeOf
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.progress.Muted
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun FoodAmountScreen(
    onBack: () -> Unit,
    onDone: (picked: FoodAmount?) -> Unit,
    onEditProduct: (barcode: String) -> Unit,
    /** The day's calories. Null when picking a food for a dish or saved meal. */
    target: Int? = null,
    viewModel: FoodAmountViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onDone(state.picked) }
    FoodAmountContent(
        state = state,
        target = target,
        onPortionChange = viewModel::onPortionChange,
        onQuantityChange = viewModel::onQuantityChange,
        onStep = viewModel::step,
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
    target: Int?,
    onPortionChange: (Portion?) -> Unit,
    onQuantityChange: (String) -> Unit,
    onStep: (isUp: Boolean) -> Unit,
    onMealChange: (Meal) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onEditProduct: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val title = if (state.isEditing) R.string.food_diary else R.string.food_add
    val food = state.food
    if (food == null) {
        FoodPage(stringResource(title), onBack, scrolls = true) {
            if (state.productProblem != null) ProductMissing(state, onEditProduct, onRetry)
            else FoodNotShown(isLoading = !state.hasFailed)
        }
        return
    }
    FoodPage(stringResource(title), onBack, scrolls = false) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FoodImage(pictureOf(food.name, food.key, food.picture), 56.dp, MaterialTheme.colorScheme.surfaceContainer)
                Text(food.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            }
            AmountSummary(state, target)
            if (state.barcode != null) ProductSource(state.barcode, state.isFromOpenFoodFacts, onEditProduct)
            Text(stringResource(R.string.food_how_much), style = MaterialTheme.typography.titleMedium)
            QuantityField(state, onQuantityChange, onStep, onSave)
            FormError(state.amountError)
            PortionChips(food, state.portion, onPortionChange)
            if (state.asksForMeal) {
                Text(stringResource(R.string.food_which_meal), style = MaterialTheme.typography.titleMedium)
                MealPicker(state.meal, onMealChange)
            }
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
        FormError(state.saveError)
        // Always on screen.
        SubmitButton(
            if (state.isEditing) stringResource(R.string.profile_save)
            else stringResource(R.string.food_add_this, (state.nutrients?.calories ?: 0.0).roundToInt()),
            isLoading = state.isSaving, onClick = onSave,
        )
    }
}

@Composable
private fun AmountSummary(state: FoodAmountState, target: Int?) = AppCard {
    val nutrients = state.nutrients ?: Nutrients.Zero
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.food_calories, countingTo(nutrients.calories.roundToInt())),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        MacroColumns(nutrients)
        val left = target?.let(state::leftAfter)
        if (left != null) {
            val text = stringResource(if (left < 0) R.string.food_over else R.string.food_left, left.absoluteValue)
            Muted(stringResource(R.string.food_after_this, text))
        }
        AllNutrients(state.food?.key.orEmpty(), nutrients)
    }
}

/** Everything else in this amount. Folded, because most of the time only the calories matter. */
@Composable
private fun AllNutrients(key: String, nutrients: Nutrients) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    TextButton({ isOpen = !isOpen }) {
        Text(stringResource(if (isOpen) R.string.nutrition_less else R.string.nutrition_all))
    }
    AnimatedVisibility(isOpen) {
        val food = listOf(EatenFood(key, "", nutrients))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Nutrient.entries.forEach { NutrientLine(intakeOf(it, food)) }
            Muted(stringResource(R.string.nutrition_daily_help))
        }
    }
}

/** The amount between two big buttons. It can be typed too. */
@Composable
private fun QuantityField(
    state: FoodAmountState,
    onChange: (String) -> Unit,
    onStep: (isUp: Boolean) -> Unit,
    onSave: () -> Unit,
) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    StepButton(R.drawable.ic_remove, R.string.food_less, state.stepped(isUp = false) != null) { onStep(false) }
    OutlinedTextField(
        value = state.quantity,
        onValueChange = { onChange(it.take(7)) },
        label = { Text(stringResource(if (state.portion == null) R.string.food_grams else R.string.food_quantity)) },
        textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
        isError = state.amountError != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSave() }),
        modifier = Modifier.weight(1f),
    )
    StepButton(R.drawable.ic_add, R.string.food_more, state.stepped(isUp = true) != null) { onStep(true) }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, @StringRes description: Int, enabled: Boolean, onClick: () -> Unit) =
    FilledTonalIconButton(onClick, Modifier.size(56.dp), enabled) { Icon(painterResource(icon), stringResource(description)) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortionChips(food: Food, selected: Portion?, onChange: (Portion?) -> Unit) = FlowRow(
    Modifier.selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val chip = @Composable { text: String, portion: Portion? ->
        FilterChip(
            selected = portion == selected,
            onClick = { onChange(portion) },
            label = { Text(text, Modifier.padding(vertical = 6.dp)) },
            modifier = Modifier.semantics { role = Role.RadioButton },
        )
    }
    food.portions.forEach { portion ->
        val grams = portion.grams
        chip(
            if (grams == null) portion.label
            else stringResource(R.string.food_portion_grams, portion.label, formatQuantity(grams)),
            portion,
        )
    }
    if (food.per100g != null) chip(stringResource(R.string.food_grams_option), null)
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
