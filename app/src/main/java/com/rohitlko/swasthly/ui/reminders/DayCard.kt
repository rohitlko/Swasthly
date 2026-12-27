package com.rohitlko.swasthly.ui.reminders

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.PlannedReminder
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.nextReminder
import com.rohitlko.swasthly.domain.timeline
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.theme.HeroDots
import com.rohitlko.swasthly.ui.theme.LightHero
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The line starts here, unless a reminder comes even earlier. It always ends at midnight. */
private const val FIRST_MINUTE = 5 * 60
private const val DAY_MINUTES = 24 * 60

/** What comes next, and the whole day as a line. Without any reminder, it suggests the first one. */
@Composable
internal fun DayCard(settings: ReminderSettings, now: LocalDateTime, onStartWeighIn: () -> Unit) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(heroBrush())
        .animateContentSize()
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        val next = settings.nextReminder(now)
        if (next == null) {
            Text(stringResource(R.string.reminders_none), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.reminders_none_text))
            Button(
                onStartWeighIn,
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(Color.White, LightHero.bottom),
            ) { Text(stringResource(R.string.reminders_start), textAlign = TextAlign.Center) }
            return@CompositionLocalProvider
        }
        val (kind, time) = next
        Column {
            Text(stringResource(R.string.reminders_next), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.reminders_next_at, stringResource(kind.title()), timeText(time.toLocalTime())),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(untilText(now, time), style = MaterialTheme.typography.titleMedium)
        }
        val plan = settings.timeline()
        DayLine(plan, now.toLocalTime())
        FlowRow(
            // The line already says it.
            Modifier.clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            plan.map { it.kind.topic() }.distinct().forEach { (name, color) ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                    Text(stringResource(name), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Text(stringResource(R.string.reminders_quiet), style = MaterialTheme.typography.bodySmall)
    }
}

/** The four meals share a name and a colour. */
private fun ReminderKind.topic(): Pair<Int, Color> = when (this) {
    ReminderKind.Weight -> title() to HeroDots.weight
    ReminderKind.Water -> title() to HeroDots.water
    ReminderKind.Workout -> title() to HeroDots.workout
    ReminderKind.Habits -> title() to HeroDots.habits
    else -> R.string.reminder_meals to HeroDots.meals
}

@Composable
private fun untilText(now: LocalDateTime, time: LocalDateTime): String {
    // Full minutes, as on the clock.
    val minutes = Duration.between(now.truncatedTo(ChronoUnit.MINUTES), time).toMinutes().toInt()
    return when {
        minutes < 60 -> stringResource(R.string.reminders_in_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.reminders_in_hours, minutes / 60)
        else -> stringResource(R.string.reminders_in_both, minutes / 60, minutes % 60)
    }
}

private val LocalTime.minutes: Int get() = hour * 60 + minute

/** One dot for each reminder. They slide when a time changes. */
@Composable
private fun DayLine(plan: List<PlannedReminder>, now: LocalTime) {
    val first = minOf(FIRST_MINUTE, plan.minOf { it.time.minutes }).toFloat()
    fun part(time: LocalTime) = ((time.minutes - first) / (DAY_MINUTES - first)).coerceIn(0f, 1f)
    val dots = plan.groupBy { it.kind }.flatMap { (kind, reminders) ->
        reminders.mapIndexed { index, reminder ->
            key(kind, index) {
                val place = animateFloatAsState(part(reminder.time), tween(600), label = "place")
                val grown = remember { Animatable(0f) }
                LaunchedEffect(Unit) { grown.animateTo(1f, tween(500)) }
                Triple(kind, place, grown)
            }
        }
    }
    val spoken = plan.map { "${stringResource(it.kind.title())} ${timeText(it.time)}" }.joinToString()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = Color.White)
    val hours = listOf(6, 12, 18).map { LocalTime.of(it, 0) }.map { it to measurer.measure(timeText(it), style) }
    val labelHeight = with(LocalDensity.current) { hours.maxOf { it.second.size.height }.toDp() }
    val gap = lerp(LightHero.top, LightHero.bottom, 0.5f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(34.dp + labelHeight)
            .semantics { contentDescription = spoken },
    ) {
        val edge = 8.dp.toPx()
        fun x(part: Float) = edge + (size.width - 2 * edge) * part
        val y = 17.dp.toPx()
        val nowX = x(part(now))
        val line = 4.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.25f), Offset(x(0f), y), Offset(x(1f), y), line, StrokeCap.Round)
        // What is already over today.
        drawLine(Color.White.copy(alpha = 0.55f), Offset(x(0f), y), Offset(nowX, y), line, StrokeCap.Round)
        hours.forEach { (hour, text) ->
            drawText(text, topLeft = Offset((x(part(hour)) - text.size.width / 2f).coerceAtLeast(0f), 34.dp.toPx()), alpha = 0.85f)
        }
        // Water comes often, so its dots are smaller.
        dots.sortedBy { it.first != ReminderKind.Water }.forEach { (kind, place, grown) ->
            val radius = (if (kind == ReminderKind.Water) 4.5.dp else 7.dp).toPx() * grown.value
            val center = Offset(x(place.value), y)
            // A thin gap, so that dots close together can still be told apart.
            drawCircle(gap, radius + 1.5.dp.toPx(), center)
            drawCircle(kind.topic().second, radius, center)
        }
        drawLine(Color.White, Offset(nowX, 0f), Offset(nowX, 34.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White, 3.5.dp.toPx(), Offset(nowX, 3.5.dp.toPx()))
    }
}
