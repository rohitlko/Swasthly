package com.rohitlko.swasthly.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.ui.gym.WeekdayLetters
import com.rohitlko.swasthly.ui.gym.locale
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Opens and closes the calendar, from the top bar. */
@Composable
internal fun CalendarButton(isOpen: Boolean, onChange: (Boolean) -> Unit) = IconAction(
    R.drawable.ic_calendar,
    stringResource(if (isOpen) R.string.calendar_hide else R.string.calendar_show),
    { onChange(!isOpen) },
)

/** A month whose days have a ring that fills up. Tapping a day shows it. */
@Composable
internal fun MonthCalendar(
    isOpen: Boolean,
    shown: ShownDay,
    /** From 0 to 1, or null for a day without a ring. */
    progressOf: (LocalDate) -> Float?,
    /** What a screen reader says after the date. */
    describe: @Composable (LocalDate) -> String,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    /** Slides to another month. Only for a page that knows the rings of every month at once. */
    slides: Boolean = false,
    footer: @Composable () -> Unit = {},
) = AnimatedVisibility(isOpen) {
    AppCard {
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MonthHeader(shown, onMoveMonth)
            WeekdayLetters()
            val grid = @Composable { month: YearMonth ->
                MonthGrid(month) { day ->
                    Day(
                        day = day,
                        month = month,
                        shown = shown,
                        progress = progressOf(day),
                        description = describe(day),
                        onClick = { onChoose(day) },
                    )
                }
            }
            if (slides) SlidingMonth(shown.month) { grid(it) } else grid(shown.month)
            footer()
        }
    }
}

/** The month's name, with arrows to the ones next to it. */
@Composable
internal fun MonthHeader(shown: ShownDay, onMoveMonth: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            shown.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale())),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
        )
        IconAction(R.drawable.ic_chevron_left, stringResource(R.string.calendar_previous), { onMoveMonth(-1) })
        IconAction(
            R.drawable.ic_chevron_right, stringResource(R.string.calendar_next), { onMoveMonth(1) },
            enabled = !shown.isThisMonth,
        )
    }
}

@Composable
internal fun SlidingMonth(month: YearMonth, content: @Composable (YearMonth) -> Unit) = AnimatedContent(
    targetState = month,
    transitionSpec = { slideInTime(isLater = targetState > initialState) },
    label = "month",
) { content(it) }

/** Whole weeks of square days. */
@Composable
internal fun MonthGrid(month: YearMonth, day: @Composable (LocalDate) -> Unit) = Column {
    calendarOf(month).chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                ) { day(it) }
            }
        }
    }
}

@Composable
private fun Day(
    day: LocalDate,
    month: YearMonth,
    shown: ShownDay,
    progress: Float?,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isShown = day == shown.day
    val isFull = progress != null && progress >= 1f
    val date = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale()))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (day > shown.today || YearMonth.from(day) != month) 0.4f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .then(if (isShown) Modifier.background(colors.secondaryContainer) else Modifier)
            .clickable(enabled = day <= shown.today, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "$date: $description"
                selected = isShown
            }
            .padding(5.dp)
            .drawBehind {
                if (progress == null) return@drawBehind
                if (isFull) return@drawBehind drawCircle(colors.primary)
                val line = 3.dp.toPx()
                val ring = Size(size.width - line, size.height - line)
                val corner = Offset(line / 2, line / 2)
                drawArc(colors.outlineVariant, 0f, 360f, false, corner, ring, style = Stroke(line))
                if (progress > 0) {
                    drawArc(colors.primary, -90f, 360f * progress, false, corner, ring, style = Stroke(line, cap = StrokeCap.Round))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (day == shown.today) FontWeight.Bold else FontWeight.Medium,
            color = when {
                isFull -> colors.onPrimary
                day == shown.today -> colors.primary
                else -> colors.onSurface
            },
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** The day on the page, with arrows to the days next to it. */
@Composable
internal fun DayHeader(shown: ShownDay, onChoose: (LocalDate) -> Unit) = PeriodHeader(
    title = dayTitle(shown.day, shown.today),
    onPrevious = { onChoose(shown.day.minusDays(1)) },
    onNext = { onChoose(shown.day.plusDays(1)) }.takeIf { !shown.isToday },
    onToday = { onChoose(shown.today) }.takeIf { !shown.isToday },
)

@Composable
internal fun dayTitle(day: LocalDate, today: LocalDate): String = when (day) {
    today -> stringResource(R.string.day_today)
    today.minusDays(1) -> stringResource(R.string.day_yesterday)
    else -> {
        val pattern = if (day.year == today.year) "EEE, d MMMM" else "EEE, d MMM yyyy"
        day.format(DateTimeFormatter.ofPattern(pattern, locale()))
    }
}

/** Like [DayHeader], for a bar that stays on screen. An older day gives it another colour. */
@Composable
internal fun DayBar(shown: ShownDay, onChoose: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (shown.isToday) colors.background else colors.secondaryContainer, label = "bar")
    Surface(modifier.fillMaxWidth(), CardShape, background, if (shown.isToday) colors.onBackground else colors.onSecondaryContainer) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = shown.day,
                transitionSpec = { slideInTime(isLater = targetState > initialState) },
                modifier = Modifier.weight(1f),
                label = "day",
            ) { day ->
                Text(
                    dayTitle(day, shown.today),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            AnimatedVisibility(!shown.isToday) {
                TextButton({ onChoose(shown.today) }) { Text(stringResource(R.string.day_today)) }
            }
            IconAction(R.drawable.ic_chevron_left, stringResource(R.string.day_previous), { onChoose(shown.day.minusDays(1)) })
            IconAction(
                R.drawable.ic_chevron_right, stringResource(R.string.day_next), { onChoose(shown.day.plusDays(1)) },
                enabled = !shown.isToday,
            )
        }
    }
}
