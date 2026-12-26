package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.barcodeKey
import com.rohitlko.swasthly.domain.FoodPicture
import com.rohitlko.swasthly.domain.PACKET
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.matchingParts
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.dayTitle
import com.rohitlko.swasthly.ui.components.pulseWhenGrowing
import com.rohitlko.swasthly.ui.progress.Muted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FoodSearchScreen(
    onChoose: (foodKey: String, Meal) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
    viewModel: FoodSearchViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val context = LocalContext.current
    var scanError by remember { mutableStateOf<Int?>(null) }
    val choose = { key: String -> onChoose(key, viewModel.state.meal) }
    FoodSearchContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onMealChange = viewModel::onMealChange,
        onChoose = choose,
        onQuickAdd = viewModel::quickAdd,
        onAddMeal = viewModel::addMeal,
        onUndo = viewModel::undoAdd,
        onUndoOver = viewModel::forgetAdded,
        onOpenMyFood = onOpenMyFood,
        onBack = onBack,
        onScan = {
            scanError = null
            scanBarcode(context, { choose(barcodeKey(it)) }, { scanError = it })
        },
        scanError = scanError,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodSearchContent(
    state: FoodSearchState,
    onQueryChange: (String) -> Unit,
    onMealChange: (Meal) -> Unit,
    onChoose: (foodKey: String) -> Unit,
    onQuickAdd: (FoodChoice) -> Unit,
    onAddMeal: (SavedMeal) -> Unit,
    onUndo: () -> Unit,
    onUndoOver: (AddedFood) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
    onScan: () -> Unit,
    @StringRes scanError: Int?,
) = AppPage(
    title = stringResource(R.string.food_add),
    onBack = onBack,
    actions = { if (state.isLogging) TextButton(onOpenMyFood) { Text(stringResource(R.string.my_food_short)) } },
) { innerPadding ->
    // While typing, the list needs the space.
    val isTyping = WindowInsets.isImeVisible
    Box(
        Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 480.dp)) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.isLogging) {
                    if (state.day != null && state.today != null && state.day != state.today) {
                        Tag(dayTitle(state.day, state.today))
                    }
                    MealPicker(state.meal, onMealChange)
                }
                SearchBar(state.query, onQueryChange, onScan)
                FormError(scanError)
                FormError(state.addError)
            }
            val list = FoodListActions(state.added?.key, onChoose, onQuickAdd, onAddMeal, state.pictures)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (state.query.isBlank()) FoodTabs(state, list) else SearchResults(state, list)
                UndoMessage(
                    change = state.added,
                    text = state.added?.let { stringResource(R.string.food_added, it.name) }.orEmpty(),
                    onUndo = onUndo,
                    onOver = onUndoOver,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            if (!isTyping) {
                Text(
                    stringResource(R.string.food_source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            AnimatedVisibility(state.mealFoods.isNotEmpty() && !isTyping) { MealTotal(state.meal, state.mealFoods, onBack) }
        }
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, onScan: () -> Unit) {
    val label = stringResource(R.string.food_search_label)
    TextField(
        value = query,
        onValueChange = { onChange(it.take(60)) },
        placeholder = { Text(label) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            Row {
                if (query.isNotEmpty()) IconAction(R.drawable.ic_close, stringResource(R.string.food_search_clear), { onChange("") })
                IconAction(R.drawable.ic_scan, stringResource(R.string.product_scan), onScan)
            }
        },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
    )
}

private class FoodListActions(
    /** Just added, so its button shows a tick. */
    val addedKey: String?,
    val onChoose: (foodKey: String) -> Unit,
    val onQuickAdd: (FoodChoice) -> Unit,
    val onAddMeal: (SavedMeal) -> Unit,
    val pictures: Map<String, String>,
)

private enum class FoodTab(@StringRes val title: Int, @StringRes val emptyText: Int) {
    Recent(R.string.food_recent, R.string.food_recent_empty),
    Dishes(R.string.my_dishes, R.string.my_dishes_empty),
    Meals(R.string.saved_meals, R.string.saved_meals_empty),
}

@Composable
private fun FoodTabs(state: FoodSearchState, actions: FoodListActions) {
    // For a dish or a saved meal, only show what can be used there.
    val tabs = if (state.isLogging) FoodTab.entries
    else FoodTab.entries.filter { it == FoodTab.Recent || it == FoodTab.Dishes && state.dishes.isNotEmpty() }
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    Column {
        if (tabs.size > 1) {
            PrimaryTabRow(pager.currentPage.coerceAtMost(tabs.lastIndex), containerColor = MaterialTheme.colorScheme.background) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = index == pager.currentPage,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        text = { Text(stringResource(tab.title), textAlign = TextAlign.Center) },
                    )
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f), key = { tabs[it] }) { page ->
            val tab = tabs[page]
            FoodList {
                val count = when (tab) {
                    FoodTab.Recent -> state.recent.size
                    FoodTab.Dishes -> state.dishes.size
                    FoodTab.Meals -> state.meals.size
                }
                if (count == 0) item { EmptyNote(Meal.Lunch.icon(), stringResource(tab.emptyText)) }
                when (tab) {
                    FoodTab.Recent -> items(state.recent, { it.key }) { FoodRow(it, "", actions) }
                    FoodTab.Dishes -> items(state.dishes, { it.key }) { FoodRow(it, "", actions) }
                    FoodTab.Meals -> items(state.meals, { it.key }) { SavedMealRow(it, "", actions) }
                }
            }
        }
    }
}

@Composable
private fun SearchResults(state: FoodSearchState, actions: FoodListActions) {
    // New results start at the top, but coming back from a food keeps the place.
    val listState = rememberSaveable(state.results, saver = LazyListState.Saver) { LazyListState() }
    FoodList(listState) {
        if (state.barcode != null) {
            item {
                ChoiceRow(
                    AnnotatedString(stringResource(R.string.product_barcode, state.barcode)),
                    stringResource(R.string.product_look_up),
                    PACKET,
                    onClick = { actions.onChoose(barcodeKey(state.barcode)) },
                )
            }
            return@FoodList
        }
        items(state.meals, { it.key }) { SavedMealRow(it, state.query, actions) }
        items(state.dishes, { it.key }) { FoodRow(it, state.query, actions) }
        items(state.results.orEmpty(), { it.key }) { FoodRow(it, state.query, actions) }
        if (state.results?.isEmpty() == true && state.meals.isEmpty() && state.dishes.isEmpty()) {
            val isNumber = state.query.count { it.isDigit() } >= 8
            item {
                val text = if (isNumber) R.string.product_bad_number else R.string.food_no_results
                EmptyNote(R.drawable.ic_search, stringResource(text))
            }
        }
    }
}

@Composable
private fun FoodList(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) = LazyColumn(
    state = state,
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
)

@Composable
private fun FoodRow(food: FoodChoice, query: String, actions: FoodListActions) {
    val last = food.last
    ChoiceRow(
        name = highlighted(food.name, query),
        details = when {
            last != null -> stringResource(R.string.food_last_time, amountText(last), last.nutrients.calories.roundToInt())
            food.isDish -> stringResource(R.string.my_dish_per_serving, food.calories.roundToInt())
            else -> stringResource(R.string.food_per_100, food.calories.roundToInt())
        },
        picture = remember(food) { pictureOf(food.name, food.key, food.picture) },
        tag = R.string.my_dish.takeIf { food.isDish },
        onClick = { actions.onChoose(food.key) },
    ) {
        if (last != null) QuickAddButton(food.name, food.key == actions.addedKey) { actions.onQuickAdd(food) }
    }
}

@Composable
private fun SavedMealRow(meal: SavedMeal, query: String, actions: FoodListActions) = ChoiceRow(
    name = highlighted(meal.name, query),
    details = mealText(meal),
    picture = remember(meal, actions.pictures) { pictureOf(meal, actions.pictures) },
    tag = R.string.meal_tag.takeIf { query.isNotEmpty() },
    onClick = { actions.onAddMeal(meal) },
) { QuickAddButton(meal.name, meal.key == actions.addedKey) { actions.onAddMeal(meal) } }

@Composable
private fun ChoiceRow(
    name: AnnotatedString,
    details: String,
    picture: FoodPicture,
    @StringRes tag: Int? = null,
    onClick: () -> Unit,
    button: @Composable () -> Unit = {},
) = AppCard(onClick = onClick) {
    Row(
        Modifier
            .heightIn(min = 60.dp)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodImage(picture)
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f, fill = false))
                if (tag != null) Tag(stringResource(tag))
            }
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        button()
    }
}

/** Shows a tick for as long as it can be undone. */
@Composable
private fun QuickAddButton(name: String, isAdded: Boolean, onAdd: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (isAdded) colors.primary else colors.secondaryContainer, label = "added")
    FilledTonalIconButton(
        onClick = {
            if (!isAdded) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onAdd()
        },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = background,
            contentColor = if (isAdded) colors.onPrimary else colors.onSecondaryContainer,
        ),
        modifier = Modifier.pulseWhenGrowing(if (isAdded) 1 else 0),
    ) {
        AnimatedContent(isAdded, label = "icon") { added ->
            Icon(
                painterResource(if (added) R.drawable.ic_check else R.drawable.ic_add),
                stringResource(if (added) R.string.food_added else R.string.food_quick_add, name),
            )
        }
    }
}

/** What was typed stands out in the name. */
@Composable
private fun highlighted(name: String, query: String): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return remember(name, query, color) {
        buildAnnotatedString {
            append(name)
            matchingParts(name, query).forEach {
                addStyle(SpanStyle(color, fontWeight = FontWeight.Bold), it.first, it.last + 1)
            }
        }
    }
}

/** What the chosen meal has so far, on that day. */
@Composable
private fun MealTotal(meal: Meal, foods: List<FoodEntry>, onDone: () -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(meal.text()), style = MaterialTheme.typography.titleMedium)
            val calories = countingTo(foods.sumOf { it.nutrients.calories }.roundToInt())
            Muted(pluralStringResource(R.plurals.meal_summary, foods.size, foods.size, calories))
        }
        Button(onDone) { Text(stringResource(R.string.food_done)) }
    }
}
