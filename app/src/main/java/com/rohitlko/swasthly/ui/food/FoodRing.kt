package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.macroShares
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.WeekRings
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.progress.Muted
import com.rohitlko.swasthly.ui.theme.DarkMacros
import com.rohitlko.swasthly.ui.theme.LightMacros
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** The day's calories in a ring, with protein, carbs and fat next to it. Below that, the last seven days. */
@Composable
internal fun DaySummary(state: FoodDayState, target: Int, onChoose: (LocalDate) -> Unit, onOpenNutrition: () -> Unit) = AppCard {
    val day = state.shown.day
    val calories = state.days.caloriesOn(day, target)
    val eaten = state.days.eatenOn(day)
    // While another day loads, the ring stays where it was and only the numbers fade away.
    val isLoading = eaten == null && day !in state.days.failed
    val last = remember { arrayOfNulls<Pair<CaloriesLeft, Nutrients>>(1) }
    if (calories != null && eaten != null) last[0] = calories to eaten
    val shown = last[0]?.takeIf { calories != null || isLoading }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            shown != null -> {
                val (shownCalories, shownEaten) = shown
                val alpha by animateFloatAsState(
                    targetValue = if (isLoading) 0f else 1f,
                    animationSpec = tween(200, delayMillis = if (isLoading) 200 else 0),
                    label = "numbers",
                )
                // Large text needs the whole width.
                if (LocalDensity.current.fontScale > 1.2f) {
                    CalorieRing(
                        shownCalories, 190.dp, alpha,
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenNutrition),
                    )
                    Macros(shownEaten, Modifier.alpha(alpha))
                } else {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenNutrition),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CalorieRing(shownCalories, 152.dp, alpha)
                        Macros(
                            shownEaten,
                            Modifier
                                .weight(1f)
                                .alpha(alpha),
                        )
                    }
                }
                Muted(
                    if (shownCalories.addsBurnt && shownCalories.burnt > 0) {
                        stringResource(R.string.food_target_burnt, shownCalories.target, shownCalories.burnt)
                    } else {
                        stringResource(R.string.food_target, shownCalories.target)
                    },
                )
                FilledTonalButton(onOpenNutrition, Modifier.fillMaxWidth()) { Text(stringResource(R.string.nutrition_all)) }
            }
            isLoading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            // The food is there, but not what's needed to compare it with the target.
            eaten != null -> {
                NutrientsSummary(eaten)
                FormError(R.string.calories_error_load)
            }
            else -> FormError(R.string.food_error_load)
        }
        WeekRings(
            shown = state.shown,
            // Never a tick: eating up to a number isn't a success or a failure.
            statusOf = {
                val eatenThen = state.days.eatenOn(it)
                when {
                    eatenThen == null -> HabitDay.NotPlanned
                    it == state.shown.today || eatenThen.calories > 0 -> HabitDay.Open
                    else -> HabitDay.Missed
                }
            },
            progressOf = { state.days.caloriesOn(it, target)?.progress ?: 0f },
            describe = { state.days.eatenOn(it)?.let { eaten -> caloriesText(eaten) } },
            onChoose = onChoose,
        )
    }
}

@Composable
internal fun caloriesText(nutrients: Nutrients) =
    stringResource(R.string.food_calories, nutrients.calories.roundToInt())

@Composable
private fun CalorieRing(calories: CaloriesLeft, size: Dp, alpha: Float, modifier: Modifier = Modifier) {
    // Fills from empty when the page opens.
    val filled = remember { Animatable(0f) }
    LaunchedEffect(calories.progress) { filled.animateTo(calories.progress, tween(900, easing = FastOutSlowInEasing)) }
    val eaten = countingTo(calories.eaten, startsAtZero = true)
    val left = stringResource(
        if (calories.left < 0) R.string.food_over else R.string.food_left, calories.left.absoluteValue,
    )
    val spoken = stringResource(R.string.food_calories, calories.eaten) + ", " + left
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(size)
            .clearAndSetSemantics { if (alpha > 0) text = AnnotatedString(spoken) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val line = 13.dp.toPx()
            val corner = Offset(line / 2, line / 2)
            val area = Size(this.size.width - line, this.size.height - line)
            drawArc(colors.secondaryContainer, 0f, 360f, false, corner, area, style = Stroke(line))
            // A round end would show a dot even when nothing was eaten.
            if (filled.value > 0) {
                drawArc(colors.primary, -90f, 360 * filled.value, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
            }
        }
        Column(Modifier.alpha(alpha), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.calories_number, eaten),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(left, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun Macros(eaten: Nutrients, modifier: Modifier = Modifier) {
    val colors = macroColors()
    val shares = eaten.macroShares()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Macro(R.string.macro_protein, eaten.protein, shares?.protein, colors.protein)
        Macro(R.string.macro_carbs, eaten.carbs, shares?.carbs, colors.carbs)
        Macro(R.string.macro_fat, eaten.fat, shares?.fat, colors.fat)
    }
}

/** The theme is dark when its background is. */
@Composable
private fun macroColors() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkMacros else LightMacros

/** Three columns that fill up with each one's share of the calories. */
@Composable
internal fun MacroColumns(eaten: Nutrients) {
    val colors = macroColors()
    val shares = eaten.macroShares()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MacroColumn(R.string.macro_protein, eaten.protein, shares?.protein, colors.protein, Modifier.weight(1f))
        MacroColumn(R.string.macro_carbs, eaten.carbs, shares?.carbs, colors.carbs, Modifier.weight(1f))
        MacroColumn(R.string.macro_fat, eaten.fat, shares?.fat, colors.fat, Modifier.weight(1f))
    }
}

@Composable
private fun MacroColumn(@StringRes name: Int, grams: Double, share: Int?, color: Color, modifier: Modifier) {
    val height = remember { Animatable(0f) }
    LaunchedEffect(share) { height.animateTo((share ?: 0) / 100f, spring(0.7f, Spring.StiffnessLow)) }
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            // Read out as one item.
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(name),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            stringResource(R.string.macro_grams, countingTo(grams.roundToInt())),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            share?.let { stringResource(R.string.habits_percent, it) }.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Below the text, so the edge never runs through a number.
        Canvas(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(56.dp),
        ) {
            val top = size.height * (1 - height.value.coerceIn(0f, 1f))
            drawRect(color.copy(alpha = 0.12f))
            drawRoundRect(
                color, Offset(0f, top), Size(size.width, size.height - top + 12.dp.toPx()), CornerRadius(12.dp.toPx()),
            )
        }
    }
}

@Composable
private fun Macro(@StringRes name: Int, grams: Double, share: Int?, color: Color) = Column(
    // Read out as one item.
    Modifier.semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(name), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(
            stringResource(R.string.macro_grams, countingTo(grams.roundToInt(), startsAtZero = true)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        if (share != null) {
            Text(
                stringResource(R.string.habits_percent, share),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .widthIn(min = 30.dp),
            )
        }
    }
    ShareBar((share ?: 0) / 100f, color)
}

/** A thin bar that glides to its new length. Only a picture: the number is written next to it. */
@Composable
internal fun ShareBar(share: Float, color: Color, modifier: Modifier = Modifier) {
    val length = remember { Animatable(0f) }
    LaunchedEffect(share) { length.animateTo(share.coerceIn(0f, 1f), tween(800, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        if (length.value > 0) {
            // At least a dot, so a small share can be seen.
            val width = (size.width * length.value).coerceAtLeast(size.height)
            drawRoundRect(color, size = Size(width, size.height), cornerRadius = corner)
        }
    }
}
