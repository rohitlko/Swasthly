package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.amount
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.domain.EatenFood
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.NutrientIntake
import com.rohitlko.swasthly.domain.NutrientUnit
import com.rohitlko.swasthly.domain.intakeOf
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.DayBar
import com.rohitlko.swasthly.ui.components.EmptyNote
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.progress.Muted
import kotlinx.coroutines.flow.map
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun NutritionScreen(onBack: () -> Unit, viewModel: NutritionViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose {}
    }
    NutritionContent(state, viewModel::choose, viewModel::showWeek, onBack)
}

/** Like the diary, it only informs: no ticks, and no red for too much. */
@Composable
fun NutritionContent(
    state: NutritionState,
    onChoose: (LocalDate) -> Unit,
    onShowWeek: (Boolean) -> Unit,
    onBack: () -> Unit,
) = FoodPage(stringResource(R.string.nutrition_title), onBack, scrolls = true) {
    DayBar(state.shown, onChoose)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(false to R.string.nutrition_day, true to R.string.nutrition_week).forEachIndexed { index, (isWeek, text) ->
            SegmentedButton(
                selected = state.isWeek == isWeek,
                onClick = { onShowWeek(isWeek) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
            ) { Text(stringResource(text)) }
        }
    }
    // While another day loads, everything stays in place and only fades, if it takes a moment.
    val last = remember { arrayOfNulls<LoadedNutrition>(1) }
    if (state.loaded != null) last[0] = state.loaded
    val loaded = last[0]
    val alpha by animateFloatAsState(
        targetValue = if (state.loaded == null) 0f else 1f,
        animationSpec = tween(200, delayMillis = if (state.loaded == null) 200 else 0),
        label = "numbers",
    )
    when {
        loaded == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        loaded.foods == null -> FormError(R.string.food_error_load)
        loaded.foods.isEmpty() ->
            EmptyNote(Meal.Lunch.icon(), stringResource(if (state.isWeek) R.string.nutrition_empty_week else R.string.nutrition_empty_day))
        else -> Column(Modifier.alpha(alpha), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NutritionCards(loaded, loaded.foods)
        }
    }
}

@Composable
private fun NutritionCards(loaded: LoadedNutrition, foods: List<EatenFood>) {
    val isWeek = loaded.from != loaded.to
    val days = if (isWeek) loaded.daysWithFood else 1
    val total = remember(loaded) { foods.map { it.nutrients }.total() * (1.0 / days) }
    val intakes = remember(loaded) { Nutrient.entries.map { intakeOf(it, foods, days) } }
    var open by rememberSaveable { mutableStateOf<Nutrient?>(null) }
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.food_calories, countingTo(total.calories.roundToInt())),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            MacroColumns(total)
            if (isWeek) {
                val format = DateTimeFormatter.ofPattern("d MMM", locale())
                Muted(pluralStringResource(R.plurals.nutrition_average, days, days, loaded.from.format(format), loaded.to.format(format)))
            }
        }
    }
    listOf(false to R.string.nutrition_enough, true to R.string.nutrition_limit).forEach { (isLimit, title) ->
        AppCard {
            Column(Modifier.padding(vertical = 16.dp)) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                )
                intakes.filter { it.nutrient.isLimit == isLimit }.forEach { intake ->
                    val isOpen = open == intake.nutrient
                    val spoken = stringResource(if (isOpen) R.string.food_unfolded else R.string.food_folded)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { open = intake.nutrient.takeIf { !isOpen } }
                            .semantics { stateDescription = spoken }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NutrientLine(intake)
                        if (isOpen) Sources(intake, loaded.pictures)
                    }
                }
            }
        }
    }
    if (intakes.any { it.isKnown && it.unknown > 0 }) Muted(stringResource(R.string.nutrition_plus_help))
    Muted(stringResource(R.string.nutrition_daily_help))
}

/** The foods that gave the most. */
@Composable
private fun Sources(intake: NutrientIntake, pictures: Map<String, String>) {
    intake.sources.forEach { source ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FoodImage(pictureOf(source.name, source.key, pictures[source.key]), 32.dp)
            Text(source.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(amountText(source.amount, intake.nutrient), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (intake.sources.isEmpty() && intake.isKnown) Muted(stringResource(R.string.nutrition_none))
    if (intake.unknown > 0) {
        Muted(pluralStringResource(R.plurals.nutrition_unknown, intake.unknown, intake.unknown, intake.foods))
    }
}

/** Like "Iron, 9 of 14 mg", with a bar. */
@Composable
internal fun NutrientLine(intake: NutrientIntake) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val nutrient = intake.nutrient
    // Large text gets a second line instead of breaking a word.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(nutrient.text()), Modifier.padding(end = 12.dp))
        if (intake.isKnown) {
            // A plus: some foods have no value, so it can be more.
            val eaten = numberText(intake.amount) + if (intake.unknown > 0) "+" else ""
            Text(
                stringResource(R.string.nutrition_of, eaten, amountText(nutrient.daily, nutrient)),
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Muted(stringResource(R.string.nutrition_no_value))
        }
    }
    if (intake.isKnown) {
        ShareBar(
            intake.share.coerceAtMost(1f),
            if (nutrient.isLimit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun amountText(amount: Double, nutrient: Nutrient): String = stringResource(
    when (nutrient.unit) {
        NutrientUnit.Gram -> R.string.nutrition_grams
        NutrientUnit.Milligram -> R.string.nutrition_milligrams
        NutrientUnit.Microgram -> R.string.nutrition_micrograms
    },
    numberText(amount),
)

/** One decimal only for small numbers, where it matters. */
@Composable
private fun numberText(amount: Double): String {
    val format = NumberFormat.getNumberInstance(locale())
    format.roundingMode = RoundingMode.HALF_UP
    format.maximumFractionDigits = if (amount < 10) 1 else 0
    return format.format(amount)
}

@StringRes
internal fun Nutrient.text(): Int = when (this) {
    Nutrient.Fibre -> R.string.nutrient_fibre
    Nutrient.Potassium -> R.string.nutrient_potassium
    Nutrient.Calcium -> R.string.nutrient_calcium
    Nutrient.Iron -> R.string.nutrient_iron
    Nutrient.Magnesium -> R.string.nutrient_magnesium
    Nutrient.Zinc -> R.string.nutrient_zinc
    Nutrient.VitaminA -> R.string.nutrient_vitamin_a
    Nutrient.VitaminC -> R.string.nutrient_vitamin_c
    Nutrient.VitaminD -> R.string.nutrient_vitamin_d
    Nutrient.VitaminB12 -> R.string.nutrient_vitamin_b12
    Nutrient.VitaminK -> R.string.nutrient_vitamin_k
    Nutrient.Folate -> R.string.nutrient_folate
    Nutrient.Sugar -> R.string.nutrient_sugar
    Nutrient.SaturatedFat -> R.string.nutrient_saturated_fat
    Nutrient.Salt -> R.string.nutrient_salt
}
