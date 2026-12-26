package com.rohitlko.swasthly.ui.water

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.mlToShown
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.dayTitle
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.gym.locale
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.PI
import kotlin.math.sin

/** How long the water keeps moving after a change. After that nothing is drawn again, which saves battery. */
private const val WAVE_MS = 3_600

/** A round glass that fills up to the goal, with the numbers inside. */
@Composable
internal fun WaterGlass(
    totalMl: Int,
    goalMl: Int,
    units: Units,
    /** While another day loads, the water stays where it was and the numbers fade away. */
    isLoading: Boolean,
    /** What a screen reader says. */
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isReached = totalMl >= goalMl
    // Filled from empty when the page opens.
    val level = remember { Animatable(0f) }
    val strength = remember { Animatable(0f) }
    val phase = remember { Animatable(0f) }
    LaunchedEffect(totalMl, goalMl) {
        launch { level.animateTo((totalMl / goalMl.toFloat()).coerceIn(0f, 1f), spring(0.6f, Spring.StiffnessVeryLow)) }
        launch { phase.animateTo(phase.value + 14f, tween(WAVE_MS, easing = LinearEasing)) }
        strength.animateTo(1f, tween(300))
        strength.animateTo(0f, tween(WAVE_MS - 300))
    }
    val rim by animateColorAsState(if (isReached) colors.tertiary else colors.outlineVariant, tween(500), label = "rim")
    val numbers by animateFloatAsState(
        targetValue = if (isLoading) 0f else 1f,
        animationSpec = tween(200, delayMillis = if (isLoading) 200 else 0),
        label = "numbers",
    )
    val shownTotal = countingTo(mlToShown(totalMl, units), startsAtZero = true)
    Box(
        modifier
            .size(232.dp)
            .clearAndSetSemantics { if (!isLoading) text = AnnotatedString(description) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val line = 5.dp.toPx()
            val radius = size.minDimension / 2 - line / 2
            drawCircle(colors.surface, radius)
            val inside = Path().apply { addOval(Rect(center, radius)) }
            clipPath(inside) {
                // The one behind is a little higher and moves the other way.
                drawWater(level.value, strength.value, -phase.value * 0.8f + 2f, SolidColor(colors.primary.copy(alpha = 0.15f)), 1.25f)
                // Deeper water is darker.
                val depth = Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.18f), colors.primary.copy(alpha = 0.55f)))
                drawWater(level.value, strength.value, phase.value, depth, 1f)
            }
            drawCircle(rim, radius, style = Stroke(line))
        }
        Column(Modifier.alpha(numbers), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "%,d".format(locale(), shownTotal),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                stringResource(R.string.water_of_goal, amountText(goalMl, units)),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
        }
    }
}

private fun DrawScope.drawWater(
    level: Float,
    strength: Float,
    phase: Float,
    brush: Brush,
    height: Float,
) {
    if (level <= 0f) return
    // Hardly any water makes hardly any waves.
    val wave = 9.dp.toPx() * height * strength * (level * 8).coerceAtMost(1f)
    val top = size.height * (1 - level)
    val water = Path().apply {
        moveTo(0f, size.height)
        val steps = 48
        for (step in 0..steps) {
            val part = step / steps.toFloat()
            lineTo(size.width * part, top + wave * sin(part * 2 * PI.toFloat() * 1.3f + phase))
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(water, brush)
}

/** The seven days up to the chosen one. Tapping one shows it. */
@Composable
internal fun WaterWeek(
    shown: ShownDay,
    /** Null if they aren't known. */
    totals: Map<LocalDate, Int>?,
    goalMl: Int,
    units: Units,
    onChoose: (LocalDate) -> Unit,
) = AnimatedContent(
    targetState = shown.day,
    transitionSpec = { slideInTime(isLater = targetState > initialState) },
    label = "week",
) { last ->
    Row(Modifier.fillMaxWidth()) {
        (6L downTo 0L).map(last::minusDays).forEach { day ->
            val ml = totals?.get(day) ?: 0
            val title = dayTitle(day, shown.today)
            val spoken = if (totals == null) title else "$title: ${amountText(ml, units)}"
            val isShown = day == shown.day
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (isShown) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                    .clickable(role = Role.Button) { onChoose(day) }
                    .semantics {
                        contentDescription = spoken
                        selected = isShown
                    }
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                val status = when {
                    totals == null -> HabitDay.NotPlanned
                    ml >= goalMl -> HabitDay.Done
                    day == shown.today -> HabitDay.Open
                    else -> HabitDay.Missed
                }
                TickMark(status, Modifier.size(32.dp), progress = ml / goalMl.toFloat())
            }
        }
    }
}

/** Adds a drink. Gives way a little under the finger. */
@Composable
internal fun DrinkButton(text: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val isPressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "press",
    )
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        interactionSource = touches,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}
