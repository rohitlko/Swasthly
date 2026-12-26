package com.rohitlko.swasthly.ui.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.domain.weeksOf
import com.rohitlko.swasthly.ui.gym.locale
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** A day with the space next to it. It gets a little wider, so that whole weeks fit on the screen. */
private val SMALLEST_CELL = 21.5.dp
private val GAP = 3.5.dp

/** One square per day and one column per week. Starts at the newest week; older ones are to the left. */
@Composable
internal fun HabitGrid(
    habit: Habit,
    year: Int,
    today: LocalDate,
    selected: LocalDate?,
    description: String,
    onSelect: (LocalDate) -> Unit,
) {
    val weeks = remember(year) { weeksOf(year) }
    val squares = remember(habit, year, today) {
        weeks.map { week -> week.map { habit.statusOf(it, today) to habit.partOf(it) } }
    }
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val locale = locale()
    val months = remember(year, style, locale) {
        weeks.mapIndexedNotNull { column, week ->
            val first = week.find { it.dayOfMonth == 1 && it.year == year } ?: return@mapIndexedNotNull null
            column to measurer.measure(first.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale), style, maxLines = 1)
        }
    }
    val letters = remember(style, locale) {
        weeks.first().map { measurer.measure(it.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style) }
    }
    val density = LocalDensity.current
    val labelHeight = with(density) { (months.maxOf { it.second.size.height } + 6.dp.roundToPx()).toDp() }
    val letterWidth = with(density) { (letters.maxOf { it.size.width } + 8.dp.roundToPx()).toDp() }
    val select by rememberUpdatedState(onSelect)

    BoxWithConstraints {
        val space = maxWidth - letterWidth
        val cellSize = space / (space / SMALLEST_CELL).toInt().coerceAtLeast(1)
        Row(
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = description },
        ) {
            Canvas(
                Modifier
                    .width(letterWidth)
                    .height(labelHeight + cellSize * 7),
            ) {
                // Every other day, so large text fits too.
                letters.forEachIndexed { row, text ->
                    val y = labelHeight.toPx() + cellSize.toPx() * row + ((cellSize - GAP).toPx() - text.size.height) / 2
                    if (row % 2 == 0) drawText(text, topLeft = Offset(0f, y))
                }
            }
            val scroll = rememberScrollState(Int.MAX_VALUE)
            val lastColumn = if (year == today.year) weeks.indexOfFirst { today in it } else weeks.lastIndex
            LaunchedEffect(scroll.viewportSize) {
                // This year's coming weeks are to the right, out of sight.
                if (scroll.viewportSize == 0 || year != today.year) return@LaunchedEffect
                scroll.scrollTo((with(density) { (cellSize * (lastColumn + 1)).toPx() } - scroll.viewportSize).roundToInt().coerceAtLeast(0))
            }
            val wave = remember { Animatable(0f) }
            LaunchedEffect(Unit) { wave.animateTo(1f, tween(900, easing = LinearEasing)) }
            Canvas(
                Modifier
                    .weight(1f)
                    .horizontalScroll(scroll)
                    .width(cellSize * weeks.size)
                    .height(labelHeight + cellSize * 7)
                    .pointerInput(weeks, today, cellSize) {
                        detectTapGestures { tap ->
                            val column = (tap.x / cellSize.toPx()).toInt()
                            val row = ((tap.y - labelHeight.toPx()) / cellSize.toPx()).toInt()
                            val day = weeks.getOrNull(column)?.getOrNull(row)
                            if (tap.y >= labelHeight.toPx() && day != null && day.year == year && day <= today) select(day)
                        }
                    },
            ) {
                val cell = cellSize.toPx()
                val side = (cellSize - GAP).toPx()
                val corner = CornerRadius(5.dp.toPx())
                val top = labelHeight.toPx()
                months.forEach { (column, text) ->
                    if (column * cell + text.size.width <= size.width) drawText(text, topLeft = Offset(column * cell, 0f))
                }
                val firstShown = scroll.value / cell
                val shown = (scroll.viewportSize / cell).coerceAtLeast(1f)
                weeks.forEachIndexed { column, week ->
                    week.forEachIndexed { row, day ->
                        if (day.year != year) return@forEachIndexed
                        val (status, part) = squares[column][row]
                        // From the left and from the top, each square a little after the one before.
                        val delay = 0.7f * ((column - firstShown) / shown * 0.8f + row / 7f * 0.2f).coerceIn(0f, 1f)
                        val grown = ((wave.value - delay) / 0.3f).coerceIn(0f, 1f)
                        val small = side * (1 - grown) / 2
                        val corners = Offset(column * cell + small, top + row * cell + small)
                        val square = Size(side * grown, side * grown)
                        val color: Color = when {
                            day > today -> colors.onSurface.copy(alpha = 0.04f)
                            status == HabitDay.Done -> colors.primary
                            part > 0 -> colors.primary.copy(alpha = 0.3f + 0.35f * part.coerceAtMost(1f))
                            status == HabitDay.NotPlanned -> colors.onSurface.copy(alpha = 0.07f)
                            else -> colors.primary.copy(alpha = 0.2f)
                        }
                        drawRoundRect(color, corners, square, corner)
                        if (day == selected || day == today) {
                            val line = if (day == selected) 2.dp.toPx() else 1.5.dp.toPx()
                            drawRoundRect(
                                if (day == selected) colors.onSurface else colors.primary,
                                corners, square, corner, Stroke(line),
                            )
                        }
                    }
                }
            }
        }
    }
}
