package com.rohitlko.swasthly.ui.food

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.components.shakeWhen
import com.rohitlko.swasthly.ui.home.MacroStrip
import com.rohitlko.swasthly.ui.progress.Muted
import com.rohitlko.swasthly.ui.water.amountText
import java.util.IdentityHashMap
import kotlin.math.roundToInt

/** The layout for editing a dish, a saved meal or a packet. "Save" is always on the screen. */
@Composable
internal fun EditorPage(
    title: String,
    isSaving: Boolean,
    @StringRes saveError: Int?,
    onSave: () -> Unit,
    onBack: () -> Unit,
    removed: RemovedFood? = null,
    onUndo: () -> Unit = {},
    onUndoOver: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = FoodPage(title, onBack, scrolls = false) {
    Box(Modifier.weight(1f)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Room for the undo message, so it never covers the last button for good.
                .padding(bottom = if (removed == null) 16.dp else 80.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        UndoMessage(
            change = removed,
            text = removed?.let { stringResource(R.string.my_food_removed, it.food.name) }.orEmpty(),
            onUndo = onUndo,
            onOver = { onUndoOver() },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
    FormError(saveError)
    SubmitButton(R.string.profile_save, isLoading = isSaving, onClick = onSave)
}

/** Taken out by the user, who can still change their mind. */
internal class RemovedFood(val index: Int, val food: FoodAmount)

internal fun List<FoodAmount>.withRestored(food: FoodAmount, index: Int): List<FoodAmount> =
    toMutableList().also { it.add(index.coerceIn(0, size), food) }

/** Shakes when [isWrong]. The [isFirst] mistake also comes into view, each time the user [tries] to save. */
@Composable
internal fun Modifier.pointsOut(isWrong: Boolean, isFirst: Boolean, tries: Int): Modifier {
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(isFirst, tries) { if (isFirst) place.bringIntoView() }
    return bringIntoViewRequester(place).shakeWhen(isWrong)
}

/** The calories on teal, with protein, carbs and fat below. */
@Composable
internal fun TotalCard(@StringRes title: Int, nutrients: Nutrients, note: String? = null) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(heroBrush()),
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            // Read out as one item.
            .semantics(mergeDescendants = true) {},
    ) {
        Text(stringResource(title), color = Color.White, style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(R.string.food_calories, countingSinceLast(nutrients.calories.roundToInt())),
            color = Color.White,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )
        if (note != null) Text(note, color = Color.White, style = MaterialTheme.typography.bodyMedium)
    }
    MacroStrip(nutrients)
}

/** Counts on from the last number, also after coming back from picking a food on another page. */
@Composable
private fun countingSinceLast(value: Int): Int {
    var target by rememberSaveable { mutableIntStateOf(value) }
    LaunchedEffect(value) { target = value }
    return animateIntAsState(target, tween(800), label = "count").value
}

/** The foods in a dish or saved meal. Tap one to change its amount, swipe it to the left to remove it. */
@Composable
internal fun FoodAmountList(
    foods: List<FoodAmount>,
    pictures: Map<String, String> = emptyMap(),
    onEdit: (Int, FoodAmount) -> Unit,
    onRemove: (Int) -> Unit,
) {
    // The same food can be in the list twice, so the key belongs to the row and not to the food.
    val ids = remember { IdentityHashMap<FoodAmount, Int>() }
    // Foods picked on another page are new when coming back.
    var known by rememberSaveable { mutableIntStateOf(foods.size) }
    LaunchedEffect(foods.size) { known = foods.size }
    val total = foods.sumOf { it.nutrients.calories }
    Column(Modifier.animateContentSize()) {
        foods.forEachIndexed { index, food ->
            key(ids.getOrPut(food) { ids.size }) {
                val shown = remember { MutableTransitionState(index < known).apply { targetState = true } }
                AnimatedVisibility(
                    shown,
                    enter = expandVertically(tween(350)) + slideInHorizontally(tween(450)) { it / 2 } + fadeIn(tween(450)),
                ) {
                    FoodAmountRow(
                        food = food,
                        picture = pictures[food.foodKey],
                        share = if (total > 0) (food.nutrients.calories / total).toFloat() else 0f,
                        onEdit = { onEdit(index, food) },
                        onRemove = { onRemove(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodAmountRow(food: FoodAmount, picture: String?, share: Float, onEdit: () -> Unit, onRemove: () -> Unit) =
    SwipeAway(stringResource(R.string.my_food_remove), onRemove) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEdit)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodImage(pictureOf(food.name, food.foodKey, picture), 48.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(food.name)
                    Muted(amountText(food))
                    ShareBar(share, MaterialTheme.colorScheme.primary, Modifier.padding(top = 4.dp))
                }
                Text(
                    stringResource(R.string.calories_number, food.nutrients.calories.roundToInt()),
                    // The same width for most numbers, so the bars can be compared.
                    Modifier.widthIn(min = 48.dp),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                )
            }
            IconAction(R.drawable.ic_close, stringResource(R.string.my_food_remove_named, food.name), onRemove)
        }
    }

/** For what most people skip. It opens by itself when it has a mistake. */
@Composable
internal fun FoldingCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    startsOpen: Boolean,
    hasMistake: Boolean,
    modifier: Modifier = Modifier,
    /** Shown while it's folded. */
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var isOpen by rememberSaveable { mutableStateOf(startsOpen) }
    LaunchedEffect(hasMistake) { if (hasMistake) isOpen = true }
    val state = stringResource(if (isOpen) R.string.food_unfolded else R.string.food_folded)
    AppCard(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isOpen = !isOpen }
                .semantics { stateDescription = state }
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            CardTitle(title, Modifier.weight(1f))
            if (!isOpen && summary != null) Muted(summary)
            val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "turn")
            Icon(painterResource(R.drawable.ic_arrow_down), contentDescription = null, Modifier.rotate(turn))
        }
        AnimatedVisibility(isOpen) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}
