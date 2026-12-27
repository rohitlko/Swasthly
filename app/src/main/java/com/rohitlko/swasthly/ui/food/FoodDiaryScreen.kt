package com.rohitlko.swasthly.ui.food

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CalendarButton
import com.rohitlko.swasthly.ui.components.DayBar
import com.rohitlko.swasthly.ui.components.MonthCalendar
import com.rohitlko.swasthly.ui.components.slideInTime
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun FoodDiaryScreen(
    profile: Profile,
    onAddFood: (LocalDate, Meal) -> Unit,
    onEdit: (FoodEntry) -> Unit,
    onSaveMeal: (LocalDate, Meal) -> Unit,
    onOpenMyFood: () -> Unit,
    onOpenNutrition: (LocalDate) -> Unit,
    onBack: (() -> Unit)?,
    viewModel: FoodDayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    val target = remember(profile, state.shown.today) { calculateCaloriePlan(profile, state.shown.today).target }
    FoodDiaryContent(
        state = state,
        target = target,
        onChoose = viewModel::choose,
        onMoveMonth = viewModel::moveMonth,
        onOpenCalendar = viewModel::openCalendar,
        onAddFood = { meal -> onAddFood(state.shown.day, meal) },
        onCopy = viewModel::copyFromDayBefore,
        onEdit = onEdit,
        onDelete = viewModel::delete,
        onUndo = viewModel::undoDelete,
        onUndoOver = viewModel::forgetDeleted,
        onSaveMeal = { meal -> onSaveMeal(state.shown.day, meal) },
        onOpenMyFood = onOpenMyFood,
        onOpenNutrition = { onOpenNutrition(state.shown.day) },
        onBack = onBack,
    )
}

@Composable
fun FoodDiaryContent(
    state: FoodDayState,
    /** Older targets aren't saved, so every day is compared with the one of now. */
    target: Int,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onOpenCalendar: (Boolean) -> Unit,
    onAddFood: (Meal) -> Unit,
    onCopy: (Meal) -> Unit,
    onEdit: (FoodEntry) -> Unit,
    onDelete: (FoodEntry) -> Unit,
    onUndo: () -> Unit,
    onUndoOver: (FoodEntry) -> Unit,
    onSaveMeal: (Meal) -> Unit,
    onOpenMyFood: () -> Unit,
    onOpenNutrition: () -> Unit,
    onBack: (() -> Unit)?,
) {
    val days = state.days
    // Stays folded on every day.
    val folded = Meal.entries.associateWith { rememberSaveable(it) { mutableStateOf(false) } }
    val actions = MealActions(onAddFood, onCopy, onSaveMeal, onEdit, onDelete, refusals = state.error)
    AppPage(
        title = stringResource(R.string.food_diary),
        onBack = onBack,
        actions = {
            TextButton(onOpenMyFood) { Text(stringResource(R.string.my_food_short)) }
            CalendarButton(state.isCalendarOpen, onOpenCalendar)
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 480.dp)) {
                // Always on screen, so it's clear which day is being changed.
                DayBar(state.shown, onChoose, Modifier.padding(horizontal = 16.dp))
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        // Room for the undo message.
                        .padding(top = 8.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MonthCalendar(
                        isOpen = state.isCalendarOpen,
                        shown = state.shown,
                        progressOf = { day ->
                            // Never quite full: a filled circle would look like a goal reached.
                            days.caloriesOn(day, target)?.takeIf { it.eaten > 0 }?.progress?.coerceAtMost(0.999f)
                        },
                        describe = { day -> days.eatenOn(day)?.let { caloriesText(it) }.orEmpty() },
                        onChoose = onChoose,
                        onMoveMonth = onMoveMonth,
                    ) { MonthAverage(state) }
                    DaySummary(state, target, onChoose, onOpenNutrition)
                    FormError(state.error)
                    AnimatedContent(
                        targetState = state.shown.day,
                        transitionSpec = { slideInTime(isLater = targetState > initialState) },
                        label = "meals",
                    ) { day ->
                        val foods = days.foods[day] ?: return@AnimatedContent
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Meal.entries.forEach { meal ->
                                MealCard(
                                    meal = meal,
                                    foods = foods.filter { it.meal == meal },
                                    dayCalories = foods.sumOf { it.nutrients.calories },
                                    isFolded = folded.getValue(meal).value,
                                    onFold = { folded.getValue(meal).value = it },
                                    copyText = copyText(days.foods[day.minusDays(1)].orEmpty().filter { it.meal == meal }, day == state.shown.today),
                                    pictures = state.pictures,
                                    actions = actions,
                                )
                            }
                        }
                    }
                }
            }
            UndoMessage(
                change = state.deleted,
                text = state.deleted?.let { stringResource(R.string.food_deleted, it.name) }.orEmpty(),
                onUndo = onUndo,
                onOver = onUndoOver,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun copyText(before: List<FoodEntry>, isToday: Boolean): String? {
    if (before.isEmpty()) return null
    val calories = before.sumOf { it.nutrients.calories }.roundToInt()
    return stringResource(if (isToday) R.string.food_copy_yesterday else R.string.food_copy_before, calories)
}

@Composable
private fun MonthAverage(state: FoodDayState) {
    val inMonth = (1..state.shown.month.lengthOfMonth()).map(state.shown.month::atDay).filter { it <= state.shown.today }
    val known = inMonth.mapNotNull(state.days::eatenOn)
    if (known.size < inMonth.size) {
        FormError(R.string.food_error_load.takeIf { inMonth.any { it in state.days.failed } })
        return
    }
    val withFood = known.filter { it.calories > 0 }
    Text(
        text = if (withFood.isEmpty()) {
            stringResource(R.string.food_month_empty)
        } else {
            val average = withFood.map { it.calories }.average().roundToInt()
            pluralStringResource(R.plurals.food_month_average, withFood.size, average, withFood.size)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

/** Offers to take back the last [change] for a few seconds. */
@Composable
internal fun <T : Any> UndoMessage(
    change: T?,
    text: String,
    onUndo: () -> Unit,
    onOver: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = remember { SnackbarHostState() }
    val undo = stringResource(R.string.water_undo)
    // The page can change while the message is shown.
    val latestUndo by rememberUpdatedState(onUndo)
    LaunchedEffect(change) {
        if (change == null) return@LaunchedEffect
        val answer = host.showSnackbar(text, undo, duration = SnackbarDuration.Short)
        if (answer == SnackbarResult.ActionPerformed) latestUndo() else onOver(change)
    }
    SnackbarHost(host, modifier)
}

/** The page layout shared by the food screens. Pages with a list scroll by themselves. */
@Composable
internal fun FoodPage(
    title: String,
    onBack: () -> Unit,
    scrolls: Boolean,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    AppPage(title, onBack, actions) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}
