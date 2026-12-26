package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.components.RoundIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun FoodDiaryScreen(
    onAddFood: (LocalDate, Meal) -> Unit,
    onEdit: (FoodEntry) -> Unit,
    onSaveMeal: (LocalDate, Meal) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    FoodDiaryContent(
        state = state,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onAddFood = { meal -> onAddFood(state.day, meal) },
        onEdit = onEdit,
        onSaveMeal = { meal -> onSaveMeal(state.day, meal) },
        onOpenMyFood = onOpenMyFood,
        onBack = onBack,
    )
}

@Composable
fun FoodDiaryContent(
    state: DiaryState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onAddFood: (Meal) -> Unit,
    onEdit: (FoodEntry) -> Unit,
    onSaveMeal: (Meal) -> Unit,
    onOpenMyFood: () -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(
        title = stringResource(R.string.food_diary),
        onBack = onBack,
        scrolls = true,
        actions = { TextButton(onOpenMyFood) { Text(stringResource(R.string.my_food_short)) } },
    ) {
        PeriodHeader(
            title = dayText(state.day, state.today),
            onPrevious = onPreviousDay,
            onNext = onNextDay.takeIf { state.day < state.today },
            onToday = null,
        )
        val entries = state.entries
        if (entries == null) {
            FoodNotShown(state.isLoading)
        } else {
            AppCard(isHighlighted = true) {
                Column(Modifier.padding(16.dp)) { NutrientsSummary(state.total) }
            }
            Meal.entries.forEach { meal ->
                MealCard(
                    meal = meal,
                    entries = entries.filter { it.meal == meal },
                    onAdd = { onAddFood(meal) },
                    onEdit = onEdit,
                    onSave = { onSaveMeal(meal) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealCard(
    meal: Meal,
    entries: List<FoodEntry>,
    onAdd: () -> Unit,
    onEdit: (FoodEntry) -> Unit,
    onSave: () -> Unit,
) {
    val name = stringResource(meal.text())
    AppCard {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIcon(meal.icon(), size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (entries.isEmpty()) {
                            stringResource(R.string.food_nothing)
                        } else {
                            stringResource(R.string.food_calories, entries.sumOf { it.nutrients.calories }.roundToInt())
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (entries.isNotEmpty()) HorizontalDivider(Modifier.padding(top = 12.dp))
            entries.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(entry) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.name)
                        Text(
                            amountText(entry.toAmount()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(stringResource(R.string.calories_number, entry.nutrients.calories.roundToInt()))
                }
            }
            FlowRow {
                TextButton(onClick = onAdd) { Text(stringResource(R.string.food_add_to, name)) }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onSave) { Text(stringResource(R.string.meal_save_as)) }
                }
            }
        }
    }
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

@Composable
private fun dayText(day: LocalDate, today: LocalDate): String = when (day) {
    today -> stringResource(R.string.day_today)
    today.minusDays(1) -> stringResource(R.string.day_yesterday)
    else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
}
