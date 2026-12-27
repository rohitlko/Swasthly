package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.MAX_PRODUCT_NAME
import com.rohitlko.swasthly.data.food.barcodeKey
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.SpacedCard
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.isTyping
import kotlinx.coroutines.flow.map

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
    val title = stringResource(R.string.product_title)
    if (state.isLoading) {
        FoodPage(title, onBack, scrolls = true) { FoodNotShown(isLoading = true) }
        return
    }
    val form = state.form
    val firstMistake = listOfNotNull(state.nameError, state.numbersError, state.moreError, state.weightError).firstOrNull()
    var tries by remember { mutableIntStateOf(0) }
    val mistake = @Composable { error: Int? -> Modifier.pointsOut(error != null, isFirst = error != null && error == firstMistake, tries) }
    EditorPage(
        title = title,
        isSaving = state.isSaving,
        saveError = state.saveError,
        onSave = {
            tries++
            onSave()
        },
        onBack = onBack,
    ) {
        Entering(0) { Look(state, mistake(state.nameError), onChange) }
        Entering(1) { TotalCard(R.string.product_per_100, form.typed) }
        Entering(2) { MainNumbers(form, state.numbersError, mistake(state.numbersError), onChange) }
        Entering(3) {
            FoldingCard(
                R.drawable.ic_chart, R.string.product_more, startsOpen = form.more.values.any { it.isNotBlank() },
                hasMistake = state.moreError != null, mistake(state.moreError),
            ) {
                Pairs(
                    PACKET_NUTRIENTS.map { nutrient ->
                        {
                            NumberField(
                                value = form.more[nutrient].orEmpty(),
                                onChange = { onChange(form.copy(more = form.more + (nutrient to it))) },
                                label = stringResource(R.string.product_grams, stringResource(nutrient.text())),
                                isError = state.moreError != null,
                            )
                        }
                    },
                )
                FormError(state.moreError)
            }
        }
        Entering(4) {
            val hasMistake = state.weightError != null
            FoldingCard(
                R.drawable.ic_scale, R.string.product_weights,
                startsOpen = form.servingGrams.isNotBlank() || form.packGrams.isNotBlank(), hasMistake, mistake(state.weightError),
            ) {
                NumberField(form.servingGrams, { onChange(form.copy(servingGrams = it)) }, R.string.product_serving_weight, hasMistake)
                NumberField(form.packGrams, { onChange(form.copy(packGrams = it)) }, R.string.product_pack_weight, hasMistake)
                FormError(state.weightError)
            }
        }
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

/** The picture follows the name, and makes room while someone types. */
@Composable
private fun Look(state: ProductEditorState, modifier: Modifier, onChange: (ProductForm) -> Unit) = Column(
    Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val form = state.form
    val size by animateDpAsState(if (isTyping()) 64.dp else 112.dp, tween(300), label = "picture")
    FoodImage(pictureOf(form.name, barcodeKey(state.barcode), null), size, MaterialTheme.colorScheme.surfaceContainer)
    if (state.barcode.isNotEmpty()) Tag(stringResource(R.string.product_barcode, state.barcode))
    Column(modifier) {
        NameField(form.name, { onChange(form.copy(name = it)) }, state.nameError, MAX_PRODUCT_NAME)
        FormError(state.nameError)
    }
}

@Composable
private fun MainNumbers(form: ProductForm, @StringRes error: Int?, modifier: Modifier, onChange: (ProductForm) -> Unit) = SpacedCard(modifier) {
    val isWrong = error != null
    CardTitle(R.string.product_main)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val color = MaterialTheme.colorScheme.onSecondaryContainer
        Icon(painterResource(R.drawable.ic_info), contentDescription = null, Modifier.size(20.dp), color)
        Text(stringResource(R.string.product_help), color = color, style = MaterialTheme.typography.bodyMedium)
    }
    Pairs(
        listOf(
            { NumberField(form.calories, { onChange(form.copy(calories = it)) }, R.string.product_calories, isWrong) },
            { NumberField(form.protein, { onChange(form.copy(protein = it)) }, R.string.product_protein, isWrong) },
            { NumberField(form.carbs, { onChange(form.copy(carbs = it)) }, R.string.product_carbs, isWrong) },
            { NumberField(form.fat, { onChange(form.copy(fat = it)) }, R.string.product_fat, isWrong) },
        ),
    )
    FormError(error)
}

/** Two next to each other, or below each other with large text. */
@Composable
private fun Pairs(fields: List<@Composable () -> Unit>) {
    val inRow = if (LocalDensity.current.fontScale > 1.2f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fields.chunked(inRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { field -> Box(Modifier.weight(1f)) { field() } }
            }
        }
    }
}
