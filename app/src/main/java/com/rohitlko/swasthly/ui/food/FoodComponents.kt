package com.rohitlko.swasthly.ui.food

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_MY_FOOD_NAME
import kotlin.math.roundToInt

/** The foods in a dish or saved meal. Tap one to change its amount. */
@Composable
internal fun FoodAmountList(
    foods: List<FoodAmount>,
    pictures: Map<String, String> = emptyMap(),
    onEdit: (Int, FoodAmount) -> Unit,
    onRemove: (Int) -> Unit,
) {
    foods.forEachIndexed { index, food ->
        val removeText = stringResource(R.string.my_food_remove_named, food.name)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onEdit(index, food) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodImage(pictureOf(food.name, food.foodKey, pictures[food.foodKey]))
                Column(Modifier.weight(1f)) {
                    Text(food.name)
                    Text(amountText(food), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.calories_number, food.nutrients.calories.roundToInt()))
            }
            TextButton(
                onClick = { onRemove(index) },
                modifier = Modifier.semantics { contentDescription = removeText },
            ) {
                Text(stringResource(R.string.my_food_remove))
            }
        }
    }
}

@Composable
internal fun amountText(food: FoodAmount): String {
    val quantity = formatQuantity(food.quantity)
    return when {
        food.portion == null -> stringResource(R.string.food_grams_amount, quantity)
        food.quantity == 1.0 -> food.portion
        else -> stringResource(R.string.food_times_portion, quantity, food.portion)
    }
}

@Composable
internal fun NameField(
    name: String,
    onChange: (String) -> Unit,
    @StringRes error: Int?,
    maxLength: Int = MAX_MY_FOOD_NAME,
) {
    OutlinedTextField(
        value = name,
        onValueChange = { onChange(it.take(maxLength)) },
        label = { Text(stringResource(R.string.my_food_name)) },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun NumberField(value: String, onChange: (String) -> Unit, @StringRes label: Int, isError: Boolean = false) =
    NumberField(value, onChange, stringResource(label), isError)

@Composable
internal fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(7)) },
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Returns what "Back" should do: ask first if something would be lost. */
@Composable
internal fun askBeforeLeaving(hasChanges: Boolean, onLeave: () -> Unit): () -> Unit {
    var isAsking by remember { mutableStateOf(false) }
    BackHandler(enabled = hasChanges) { isAsking = true }
    if (isAsking) {
        ConfirmDialog(
            title = R.string.my_food_leave_title,
            text = stringResource(R.string.my_food_leave_text),
            confirm = R.string.my_food_leave,
            onConfirm = {
                isAsking = false
                onLeave()
            },
            onDismiss = { isAsking = false },
        )
    }
    return { if (hasChanges) isAsking = true else onLeave() }
}

/** A delete button that asks first. */
@Composable
internal fun DeleteButton(name: String, enabled: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    var isAsking by remember { mutableStateOf(false) }
    TextButton(onClick = { isAsking = true }, enabled = enabled, modifier = modifier) {
        Text(stringResource(R.string.food_delete), color = MaterialTheme.colorScheme.error)
    }
    if (isAsking) {
        ConfirmDialog(
            title = R.string.my_food_delete_title,
            text = stringResource(R.string.my_food_delete_text, name),
            confirm = R.string.my_food_delete_confirm,
            onConfirm = {
                isAsking = false
                onDelete()
            },
            onDismiss = { isAsking = false },
        )
    }
}

@Composable
internal fun ConfirmDialog(
    @StringRes title: Int,
    text: String,
    @StringRes confirm: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
