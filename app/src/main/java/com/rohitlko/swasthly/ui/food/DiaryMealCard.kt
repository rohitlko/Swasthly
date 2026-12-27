package com.rohitlko.swasthly.ui.food

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.progress.Muted
import kotlin.math.roundToInt

/** What was eaten for one meal. An empty meal is only a slim line. */
@Composable
internal fun MealCard(
    meal: Meal,
    foods: List<FoodEntry>,
    /** Eaten that whole day. */
    dayCalories: Double,
    isFolded: Boolean,
    onFold: (Boolean) -> Unit,
    /** What "copy" adds. Null if there's nothing to copy. */
    copyText: String?,
    /** What the user chose for dishes, by food key. */
    pictures: Map<String, String>,
    actions: MealActions,
) = AppCard {
    val name = stringResource(meal.text())
    val calories = foods.sumOf { it.nutrients.calories }
    Column(
        Modifier
            .animateContentSize()
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val state = stringResource(if (isFolded) R.string.food_folded else R.string.food_unfolded)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (foods.isEmpty()) Modifier
                        else Modifier
                            .clickable { onFold(!isFolded) }
                            .semantics { stateDescription = state },
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIcon(meal.icon(), size = if (foods.isEmpty()) 32.dp else 40.dp)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                        if (foods.isNotEmpty()) {
                            val turn by animateFloatAsState(if (isFolded) -90f else 0f, label = "turn")
                            Icon(
                                painterResource(R.drawable.ic_arrow_down), null,
                                Modifier
                                    .padding(start = 4.dp)
                                    .size(18.dp)
                                    .rotate(turn),
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (foods.isNotEmpty()) Muted(stringResource(R.string.food_calories, calories.roundToInt()))
                }
            }
            FilledTonalIconButton({ actions.onAdd(meal) }) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.food_add_to, name))
            }
        }
        if (foods.isEmpty()) {
            if (copyText != null) TextButton({ actions.onCopy(meal) }) { Text(copyText) }
            return@Column
        }
        ShareBar(
            share = if (dayCalories > 0) (calories / dayCalories).toFloat() else 0f,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp, end = 8.dp, bottom = 4.dp),
        )
        if (isFolded) return@Column
        foods.forEach { food -> key(food.id) { FoodLine(food, pictures[food.foodKey], actions) } }
        TextButton({ actions.onSave(meal) }) { Text(stringResource(R.string.meal_save_as)) }
    }
}

internal class MealActions(
    val onAdd: (Meal) -> Unit,
    val onCopy: (Meal) -> Unit,
    val onSave: (Meal) -> Unit,
    val onEdit: (FoodEntry) -> Unit,
    val onDelete: (FoodEntry) -> Unit,
    /** Changes when deleting was refused, so the food slides back. */
    val refusals: Any?,
)

/** Tap to change it, or swipe to the left to delete it. */
@Composable
private fun FoodLine(food: FoodEntry, picture: String?, actions: MealActions) {
    val delete = stringResource(R.string.food_delete)
    SwipeAway(delete, onSwiped = { actions.onDelete(food) }, actions.refusals) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable { actions.onEdit(food) }
                .semantics {
                    // For everyone who can't swipe.
                    customActions = listOf(CustomAccessibilityAction(delete) { actions.onDelete(food); true })
                }
                .padding(top = 10.dp, end = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FoodImage(pictureOf(food.name, food.foodKey, picture))
            Column(Modifier.weight(1f)) {
                Text(food.name)
                Muted(amountText(food.toAmount()))
            }
            Text(stringResource(R.string.calories_number, food.nutrients.calories.roundToInt()))
        }
    }
}

/** Swipe to the left. There must always be another way too, for everyone who can't swipe. */
@Composable
internal fun SwipeAway(
    text: String,
    onSwiped: () -> Unit,
    /** Changes when it was refused, so the row slides back. */
    refusals: Any? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(refusals) { if (refusals != null) swipe.reset() }
    SwipeToDismissBox(
        state = swipe,
        enableDismissFromStartToEnd = false,
        onDismiss = { onSwiped() },
        modifier = Modifier.clip(RoundedCornerShape(12.dp)),
        backgroundContent = {
            // Only drawn while swiping, or its edge would shine through.
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) { Text(text, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.SemiBold) }
            }
        },
        content = content,
    )
}
