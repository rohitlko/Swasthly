package com.rohitlko.swasthly.ui.progress

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.rohitlko.swasthly.domain.axisTicks
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val CHART_HEIGHT = 220.dp
private val WIDEST_BAR = 24.dp
private val AXIS_GAP = 8.dp
private const val GROW_MILLIS = 700

/** How much later the last bar starts to grow, as a part of the whole time. */
private const val GROW_SPREAD = 0.4f

/** Where values are drawn. Every slot, a day or a week, is equally wide. */
private class Plot(val area: Rect, val slots: Int, val lowest: Double, val highest: Double) {
    val slotWidth = area.width / slots
    fun x(slot: Int) = x(slot.toFloat())
    fun x(slot: Float) = area.left + slotWidth * (slot + 0.5f)
    fun y(value: Double) = area.bottom - ((value - lowest) / (highest - lowest) * area.height).toFloat()
}

/** From 0 to 1 whenever [data] changes. Follows the phone's animation setting. */
@Composable
private fun grownIn(data: Any): Float {
    val grown = remember(data) { Animatable(0f) }
    LaunchedEffect(grown) { grown.animateTo(1f, tween(GROW_MILLIS, easing = FastOutSlowInEasing)) }
    return grown.value
}

/**
 * The bars' heights, from 0 to 1. New bars grow from the bottom, one a little after the other. With the
 * same number of bars, for example a week earlier, each one slides from its old height to the new one.
 */
@Composable
private fun slidingHeights(heights: List<Float>): List<Float> {
    val shown = remember(heights.size) { FloatArray(heights.size) }
    val from = remember(heights) { shown.copyOf() }
    val grown = grownIn(heights)
    return heights.mapIndexed { slot, height ->
        val start = GROW_SPREAD * slot / heights.size
        val part = ((grown - start) / (1 - GROW_SPREAD)).coerceIn(0f, 1f)
        lerp(from[slot], height, part).also { shown[slot] = it }
    }
}

/**
 * Thin grid lines with their numbers, and labels underneath. Tapping, or sliding a finger along,
 * selects a slot and shows [selectedText] in a bubble above it.
 *
 * @param labels one per slot, null for most of them when there are many
 * @param description read out instead of the drawing
 */
@Composable
private fun Chart(
    ticks: List<Double>,
    tickText: (Double) -> String,
    labels: List<String?>,
    description: String,
    selected: Int?,
    selectedText: String?,
    onSelect: (slot: Int?) -> Unit,
    height: Dp = CHART_HEIGHT,
    draw: DrawScope.(Plot) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState { slot: Int? ->
        if (slot != null && slot != selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSelect(slot)
    }
    // The bubble appears at the finger, and then glides along.
    val glide = remember(selected == null) { Animatable(selected?.toFloat() ?: 0f) }
    LaunchedEffect(glide, selected) {
        if (selected != null) glide.animateTo(selected.toFloat(), spring(stiffness = Spring.StiffnessMediumLow))
    }
    val scheme = MaterialTheme.colorScheme
    val bubbleText = selectedText?.let {
        measurer.measure(
            it,
            MaterialTheme.typography.labelMedium.copy(color = scheme.surface, textAlign = TextAlign.Center),
        )
    }
    // Always kept free, so the chart doesn't jump when the bubble appears.
    val bubbleSpace = measurer.measure("0\n0", MaterialTheme.typography.labelMedium).size.height
    val tickTexts = ticks.map { measurer.measure(tickText(it), style) }
    val labelTexts = labels.map { label -> label?.let { measurer.measure(it, style, maxLines = 1) } }
    val axisWidth = tickTexts.maxOf { it.size.width }
    val textHeight = tickTexts.maxOf { it.size.height }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = description
                if (selectedText != null) stateDescription = selectedText
            }
            .pointerInput(axisWidth, labels.size) {
                val left = axisWidth + AXIS_GAP.toPx()
                fun slotAt(x: Float) =
                    ((x - left) / (size.width - left) * labels.size).toInt().coerceIn(labels.indices)
                coroutineScope {
                    launch { detectTapGestures { tap -> select(slotAt(tap.x).takeIf { it != current }) } }
                    launch { detectHorizontalDragGestures { change, _ -> select(slotAt(change.position.x)) } }
                }
            },
    ) {
        val gap = AXIS_GAP.toPx()
        val area = Rect(axisWidth + gap, bubbleSpace + 2 * gap, size.width, size.height - textHeight - gap)
        val plot = Plot(area, labels.size, ticks.first(), ticks.last())
        ticks.zip(tickTexts).forEach { (tick, text) ->
            val y = plot.y(tick)
            drawLine(grid, Offset(area.left, y), Offset(area.right, y), 1.dp.toPx())
            drawText(text, topLeft = Offset(axisWidth - text.size.width.toFloat(), y - text.size.height / 2f))
        }
        var free = 0f
        labelTexts.forEachIndexed { slot, text ->
            if (text == null) return@forEachIndexed
            val width = text.size.width.toFloat()
            val x = (plot.x(slot) - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
            // With large text, a label that would touch the one before it is left out.
            if (x < free) return@forEachIndexed
            drawText(text, topLeft = Offset(x, area.bottom + gap))
            free = x + width + 4.dp.toPx()
        }
        val x = selected?.let { plot.x(glide.value) }
        if (x != null && bubbleText != null) {
            drawLine(grid.copy(alpha = 0.6f), Offset(x, area.top - gap), Offset(x, area.bottom), 1.5.dp.toPx())
        }
        draw(plot)
        if (x != null && bubbleText != null) {
            val width = bubbleText.size.width + 2 * gap
            val left = (x - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
            drawRoundRect(
                scheme.onSurface, Offset(left, 0f), Size(width, bubbleText.size.height + gap),
                CornerRadius(gap),
            )
            drawText(bubbleText, topLeft = Offset(left + gap, gap / 2))
        }
    }
}

/** One bar per slot. Null leaves its place empty. */
@Composable
internal fun BarChart(
    values: List<Double?>,
    labels: List<String?>,
    goal: Double?,
    selected: Int?,
    selectedText: String?,
    onSelect: (Int?) -> Unit,
    tickText: (Double) -> String,
    description: String,
    /** Where the axis ends. Without it, the highest value decides. */
    top: Double? = null,
    /** Every bar has a pale one behind it up to the goal, and a dot on top once it's reached. */
    isGlass: Boolean = false,
) {
    val color = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant
    val glassColor = MaterialTheme.colorScheme.secondaryContainer
    val reachedColor = MaterialTheme.colorScheme.tertiary
    // Whole numbers only: there is no half workout.
    val highest = top ?: maxOf(values.maxOf { it ?: 0.0 }, goal ?: 0.0, 3.0)
    val ticks = axisTicks(0.0, highest)
    val heights = slidingHeights(values.map { ((it ?: 0.0) / ticks.last()).toFloat() })
    Chart(ticks, tickText, labels, description, selected, selectedText, onSelect) { plot ->
        val width = minOf(plot.slotWidth - 2.dp.toPx(), plot.slotWidth * 0.7f, WIDEST_BAR.toPx())
        val corner = CornerRadius(minOf(6.dp.toPx(), width / 2))
        heights.forEachIndexed { slot, height ->
            if (isGlass && goal != null) {
                val y = plot.y(goal)
                drawRoundRect(glassColor, Offset(plot.x(slot) - width / 2, y), Size(width, plot.area.bottom - y), corner)
            }
            if (height <= 0f) return@forEachIndexed
            val left = plot.x(slot) - width / 2
            val top = plot.area.bottom - plot.area.height * height
            val bar = RoundRect(
                Rect(left, top, left + width, plot.area.bottom),
                topLeft = corner, topRight = corner,
            )
            val isFaded = selected != null && selected != slot
            val fill = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.55f)), top, plot.area.bottom)
            drawPath(Path().apply { addRoundRect(bar) }, fill, alpha = if (isFaded) 0.4f else 1f)
            if (isGlass && goal != null && (values[slot] ?: 0.0) >= goal) {
                val radius = minOf(4.dp.toPx(), plot.slotWidth * 0.35f)
                drawCircle(reachedColor, radius, Offset(plot.x(slot), top - radius - 3.dp.toPx()))
            }
        }
        if (goal != null) goalLine(plot, goal, goalColor)
    }
}

/** Dots for the weigh-ins and a stronger line for the trend. Points are slot to value. */
@Composable
internal fun WeightChart(
    dots: List<Pair<Int, Double>>,
    trend: List<Pair<Int, Double>>,
    labels: List<String?>,
    target: Double?,
    selected: Int?,
    selectedText: String?,
    onSelect: (Int?) -> Unit,
    tickText: (Double) -> String,
    description: String,
    height: Dp = CHART_HEIGHT,
) {
    val color = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val targetColor = MaterialTheme.colorScheme.onSurfaceVariant
    val shown = dots.map { it.second } + listOfNotNull(target)
    // At least two units high, so a normal day-to-day change doesn't look like a jump.
    val middle = (shown.min() + shown.max()) / 2
    val half = ((shown.max() - shown.min()) / 2).coerceAtLeast(1.0)
    val grown = grownIn(dots)
    val ticks = axisTicks(middle - half, middle + half)
    Chart(ticks, tickText, labels, description, selected, selectedText, onSelect, height) { plot ->
        if (target != null) goalLine(plot, target, targetColor)
        dots.forEach { (slot, value) ->
            val isSelected = selected == slot
            val point = Offset(plot.x(slot), plot.y(value))
            drawCircle(if (isSelected) color else dotColor, dotRadius(plot, isSelected).toPx(), point, alpha = grown)
        }
        val points = trend.map { (slot, value) -> Offset(plot.x(slot), plot.y(value)) }
        if (points.size < 2) return@Chart
        val line = smoothLine(points)
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, plot.area.bottom)
            lineTo(points.first().x, plot.area.bottom)
            close()
        }
        clipRect(right = plot.area.left + plot.area.width * grown) {
            val glow = listOf(color.copy(alpha = 0.36f), color.copy(alpha = 0f))
            drawPath(area, Brush.verticalGradient(glow, points.minOf { it.y }, plot.area.bottom))
            drawPath(line, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        // Where the trend is now.
        drawCircle(surface, 7.dp.toPx() * grown, points.last())
        drawCircle(color, 5.dp.toPx() * grown, points.last())
    }
}

/** Curves that never go above or below the points they connect. */
private fun smoothLine(points: List<Offset>) = Path().apply {
    moveTo(points.first().x, points.first().y)
    points.zipWithNext { from, to ->
        val middle = (from.x + to.x) / 2
        cubicTo(middle, from.y, middle, to.y, to.x, to.y)
    }
}

private fun DrawScope.dotRadius(plot: Plot, isSelected: Boolean): Dp =
    if (isSelected) 7.dp else if (plot.slotWidth < 8.dp.toPx()) 2.5.dp else 4.dp

private fun DrawScope.goalLine(plot: Plot, value: Double, color: Color) {
    val y = plot.y(value)
    drawLine(
        color, Offset(plot.area.left, y), Offset(plot.area.right, y), 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
    )
}
