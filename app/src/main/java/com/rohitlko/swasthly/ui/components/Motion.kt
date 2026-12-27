package com.rohitlko.swasthly.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.domain.HabitDay
import kotlinx.coroutines.flow.first
import kotlin.random.Random

// All of these stand still when animations are turned off in the phone's settings.

/** Moves to a later or an earlier day or month. */
internal fun <T> AnimatedContentTransitionScope<T>.slideInTime(isLater: Boolean): ContentTransform {
    val direction = if (isLater) SlideDirection.Start else SlideDirection.End
    return (slideIntoContainer(direction, tween(300)) { it / 3 } + fadeIn(tween(300)))
        .togetherWith(slideOutOfContainer(direction, tween(300)) { it / 3 } + fadeOut(tween(150)))
}

/** A number that rolls up when it grows, and down when it shrinks. */
@Composable
internal fun RollingNumber(value: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) = AnimatedContent(
    targetState = value,
    transitionSpec = {
        val sign = if (targetState > initialState) 1 else -1
        (slideInVertically(tween(350)) { it * sign } + fadeIn(tween(350)))
            .togetherWith(slideOutVertically(tween(350)) { -it * sign } + fadeOut(tween(200)))
    },
    modifier = modifier,
    label = "number",
) { content(it) }

/** [value], counting up or down to it when it changes. */
@Composable
internal fun countingTo(value: Int, startsAtZero: Boolean = false): Int {
    var target by remember { mutableIntStateOf(if (startsAtZero) 0 else value) }
    LaunchedEffect(value) { target = value }
    return animateIntAsState(target, tween(800), label = "count").value
}

/** Gets a little bigger for a moment when [value] grows. */
@Composable
internal fun Modifier.pulseWhenGrowing(value: Int, peak: Float = 1.25f, origin: TransformOrigin = TransformOrigin.Center): Modifier {
    var last by remember { mutableIntStateOf(value) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(value) {
        val grew = value > last
        last = value
        if (grew) scale.animateTo(peak, tween(160))
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        transformOrigin = origin
    }
}

/** Gives way a little under the finger. */
@Composable
internal fun Modifier.shrinkWhenPressed(touches: InteractionSource, pressed: Float = 0.94f): Modifier {
    val isPressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Shakes briefly from side to side whenever something turns out to be wrong. */
@Composable
internal fun Modifier.shakeWhen(isWrong: Boolean): Modifier {
    val shift = remember { Animatable(0f) }
    LaunchedEffect(isWrong) {
        if (isWrong) for (to in listOf(-8f, 7f, -5f, 3f, 0f)) shift.animateTo(to, tween(55))
        else shift.snapTo(0f)
    }
    return graphicsLayer { translationX = shift.value * density }
}

/** Rises into place when the page is first opened, a moment after the one before it. */
@Composable
internal fun Entering(order: Int, content: @Composable () -> Unit) {
    // Not again when coming back to the page.
    var hasEntered by rememberSaveable { mutableStateOf(false) }
    val shown = remember { Animatable(if (hasEntered) 1f else 0f) }
    LaunchedEffect(Unit) {
        hasEntered = true
        shown.animateTo(1f, tween(450, delayMillis = order * 70, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = shown.value
            translationY = (1 - shown.value) * 40.dp.toPx()
        },
    ) { content() }
}

/** How a habit's day went. When done, the circle fills with a bounce and the tick draws itself. */
@Composable
internal fun TickMark(
    status: HabitDay,
    modifier: Modifier = Modifier,
    showsTick: Boolean = true,
    /** From 0 to 1: the part of the target that was reached. */
    progress: Float = 0f,
) {
    val colors = MaterialTheme.colorScheme
    val isDone = status == HabitDay.Done
    val fill by animateFloatAsState(
        targetValue = if (isDone) 1f else 0f,
        animationSpec = if (isDone) spring(0.45f, Spring.StiffnessMediumLow) else tween(180),
        label = "fill",
    )
    val tick by animateFloatAsState(
        targetValue = if (isDone) 1f else 0f,
        animationSpec = if (isDone) tween(280, delayMillis = 120) else tween(80),
        label = "tick",
    )
    val part by animateFloatAsState(progress.coerceIn(0f, 1f), tween(350), label = "part")
    Canvas(modifier) {
        val radius = size.minDimension / 2 - 2.dp.toPx()
        when (status) {
            HabitDay.Missed -> drawCircle(colors.outline, radius, style = Stroke(1.5.dp.toPx()))
            // A ring that fills up starts pale.
            HabitDay.Open ->
                if (part > 0) drawCircle(colors.outline.copy(alpha = 0.45f), radius, style = Stroke(2.dp.toPx()))
                else drawCircle(colors.primary, radius, style = Stroke(2.dp.toPx()))
            HabitDay.NotPlanned -> if (showsTick) drawCircle(colors.outline, 2.5.dp.toPx())
            HabitDay.Done -> Unit
        }
        if (part > 0 && !isDone) {
            val line = 3.5.dp.toPx()
            val inner = radius - line / 2 + 1.dp.toPx()
            drawArc(
                colors.primary, -90f, 360f * part, false, center - Offset(inner, inner), Size(inner * 2, inner * 2),
                style = Stroke(line, cap = StrokeCap.Round),
            )
        }
        if (fill > 0) drawCircle(colors.primary, radius * fill)
        if (showsTick && tick > 0) drawTick(tick, colors.onPrimary)
    }
}

/** A tick that draws itself as soon as it's shown. */
@Composable
internal fun DrawnTick(modifier: Modifier = Modifier) {
    var isTicked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { isTicked = true }
    TickMark(if (isTicked) HabitDay.Done else HabitDay.Missed, modifier)
}

private fun DrawScope.drawTick(progress: Float, color: Color) {
    val side = size.minDimension
    fun at(x: Float, y: Float) = Offset(center.x + (x - 0.5f) * side, center.y + (y - 0.5f) * side)
    val start = at(0.30f, 0.52f)
    val corner = at(0.44f, 0.66f)
    val end = at(0.71f, 0.37f)
    // The short line takes the first third of the time.
    val width = side * 0.085f
    drawLine(color, start, lerpOffset(start, corner, (progress * 3).coerceAtMost(1f)), width, StrokeCap.Round)
    if (progress > 1 / 3f) drawLine(color, corner, lerpOffset(corner, end, (progress - 1 / 3f) * 1.5f), width, StrokeCap.Round)
}

private fun lerpOffset(from: Offset, to: Offset, fraction: Float) = from + (to - from) * fraction

private const val CONFETTI_PIECES = 70

/** Falls once each time [burst] goes up. It only draws, so everything below can still be tapped. */
@Composable
internal fun Confetti(burst: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val time = remember { Animatable(1f) }
    // Nothing falls again when the page comes back, for example after turning the phone.
    var last by remember { mutableIntStateOf(burst) }
    LaunchedEffect(burst) {
        if (burst == last) return@LaunchedEffect
        last = burst
        time.snapTo(0f)
        time.animateTo(1f, tween(1_800, easing = LinearEasing))
    }
    val paper = listOf(scheme.primary, scheme.tertiary, scheme.primaryContainer, lerp(scheme.tertiary, scheme.tertiaryContainer, 0.6f))
    Canvas(modifier) {
        val t = time.value
        if (t >= 1f) return@Canvas
        val random = Random(burst)
        repeat(CONFETTI_PIECES) { index ->
            val speed = Offset((random.nextFloat() - 0.5f) * 1.5f, -0.25f - random.nextFloat() * 0.55f)
            val turn = random.nextFloat() * 1_080 - 540
            val piece = Size((5 + random.nextInt(5)).dp.toPx(), (8 + random.nextInt(6)).dp.toPx())
            val x = size.width * (0.5f + speed.x * t)
            val y = size.height * (0.4f + speed.y * t + 1.3f * t * t)
            rotate(turn * t, Offset(x, y)) {
                drawRect(
                    color = paper[index % paper.size],
                    topLeft = Offset(x - piece.width / 2, y - piece.height / 2),
                    size = piece,
                    alpha = ((1 - t) * 3).coerceAtMost(1f),
                )
            }
        }
    }
}
