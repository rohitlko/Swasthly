package com.rohitlko.swasthly.ui.habits

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.canTick
import com.rohitlko.swasthly.domain.statusOf
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.components.MonthGrid
import com.rohitlko.swasthly.ui.components.MonthHeader
import com.rohitlko.swasthly.ui.components.RollingNumber
import com.rohitlko.swasthly.ui.components.SlidingMonth
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.pulseWhenGrowing
import com.rohitlko.swasthly.ui.components.slideInTime
import com.rohitlko.swasthly.ui.gym.WeekdayLetters
import com.rohitlko.swasthly.ui.gym.locale
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** The streak of all habits together. */
@Composable
internal fun StreakCard(streaks: HabitStreaks) = AppCard(isHighlighted = true) {
    Row(
        Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The numbers next to it say the same.
        Text(
            "🔥",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier
                .pulseWhenGrowing(streaks.current)
                .clearAndSetSemantics { },
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                listOf(R.string.habits_current_streak to streaks.current, R.string.habits_best_streak to streaks.best)
                    .forEach { (label, days) ->
                        // Read as one: "Current streak, 4 days".
                        Column(
                            Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {},
                        ) {
                            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                            RollingNumber(days) {
                                Text(
                                    pluralStringResource(R.plurals.habits_days, it, it),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
            }
            Text(stringResource(R.string.habits_streak_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun HabitCard(
    habit: HabitItem,
    shown: ShownDay,
    onSetDone: (day: LocalDate, isDone: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var isCalendarOpen by rememberSaveable { mutableStateOf(false) }
    AppCard {
        Column(Modifier.padding(start = 16.dp, top = 6.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val days = daysText(habit.weekdays)
                TickRow(
                    title = habit.name,
                    subtitle = if (habit.isPlanned) days else stringResource(R.string.habits_not_planned, days),
                    isDone = habit.isDone,
                    enabled = habit.isPlanned,
                    modifier = Modifier.weight(1f),
                ) { onSetDone(shown.day, it) }
                IconAction(
                    R.drawable.ic_calendar,
                    stringResource(if (isCalendarOpen) R.string.habits_calendar_hide else R.string.habits_calendar_show, habit.name),
                    { isCalendarOpen = !isCalendarOpen },
                )
                HabitMenu(habit.name, onEdit, onDelete)
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.pulseWhenGrowing(habit.streaks.current, peak = 1.12f, TransformOrigin(0f, 0.5f))) {
                    Tag(streakText(habit.streaks), isAccent = habit.streaks.current > 0)
                }
                AnimatedContent(
                    targetState = isCalendarOpen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "calendar",
                ) { isOpen ->
                    if (isOpen) HabitMonth(habit.habit, shown, onSetDone) else HabitWeek(habit.habit, shown, onSetDone)
                }
            }
        }
    }
}

@Composable
private fun HabitMenu(name: String, onEdit: () -> Unit, onDelete: () -> Unit) = Box {
    var isOpen by remember { mutableStateOf(false) }
    IconAction(R.drawable.ic_more, stringResource(R.string.habits_more, name), { isOpen = true })
    DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
        listOf(R.string.habits_edit_button to onEdit, R.string.habits_delete_button to onDelete).forEach { (text, action) ->
            DropdownMenuItem(
                text = { Text(stringResource(text)) },
                onClick = {
                    isOpen = false
                    action()
                },
            )
        }
    }
}

/** Seven days ending on the chosen one. */
@Composable
private fun HabitWeek(habit: Habit, shown: ShownDay, onSetDone: (LocalDate, Boolean) -> Unit) = AnimatedContent(
    targetState = shown.day,
    transitionSpec = { slideInTime(isLater = targetState > initialState) },
    label = "week",
) { last ->
    Row(Modifier.fillMaxWidth()) {
        (6L downTo 0L).map(last::minusDays).forEach { day ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .dayToggle(habit, day, shown, onSetDone)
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
                TickMark(habit.statusOf(day, shown.today), Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun HabitMonth(habit: Habit, shown: ShownDay, onSetDone: (LocalDate, Boolean) -> Unit) {
    // Follows the page's day, but can be browsed on its own.
    var browsed by remember(shown.day, shown.today) { mutableStateOf(shown.choose(shown.day)) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MonthHeader(browsed) { browsed = browsed.moveMonth(it) }
        WeekdayLetters()
        SlidingMonth(browsed.month) { month ->
            MonthGrid(month) { day ->
                if (YearMonth.from(day) == month) HabitMonthDay(habit, day, shown, onSetDone)
            }
        }
        val statuses = (1..browsed.month.lengthOfMonth()).map { habit.statusOf(browsed.month.atDay(it), shown.today) }
        val done = statuses.count { it == HabitDay.Done }
        val planned = done + statuses.count { it == HabitDay.Missed }
        Text(
            text = if (planned == 0) {
                stringResource(R.string.habits_month_empty)
            } else {
                pluralStringResource(R.plurals.habits_month_done, planned, done, planned)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
}

@Composable
private fun HabitMonthDay(habit: Habit, day: LocalDate, shown: ShownDay, onSetDone: (LocalDate, Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val status = habit.statusOf(day, shown.today)
    val isFuture = day > shown.today
    Box(
        Modifier
            .fillMaxSize()
            .dayToggle(habit, day, shown, onSetDone),
        contentAlignment = Alignment.Center,
    ) {
        TickMark(
            status = if (isFuture) HabitDay.NotPlanned else status,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.5.dp),
            showsTick = false,
        )
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (day == shown.today) FontWeight.Bold else FontWeight.Medium,
            color = when {
                status == HabitDay.Done -> colors.onPrimary
                isFuture -> colors.onSurface.copy(alpha = 0.4f)
                status == HabitDay.NotPlanned -> colors.onSurfaceVariant
                else -> colors.onSurface
            },
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
        if (!isFuture && status == HabitDay.NotPlanned) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .background(colors.outline, RoundedCornerShape(50)),
            )
        }
    }
}

/** A past day can be ticked right where it is. The day the page shows has a background. */
@Composable
private fun Modifier.dayToggle(
    habit: Habit,
    day: LocalDate,
    shown: ShownDay,
    onSetDone: (LocalDate, Boolean) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val date = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale()))
    val background = MaterialTheme.colorScheme.secondaryContainer
    return clip(RoundedCornerShape(12.dp))
        .then(if (day == shown.day) Modifier.background(background) else Modifier)
        .toggleable(value = day in habit.doneDates, enabled = habit.canTick(day, shown.today), role = Role.Checkbox) {
            if (it) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onSetDone(day, it)
        }
        .semantics { contentDescription = "${habit.name}: $date" }
}
