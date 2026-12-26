package com.rohitlko.swasthly.ui.habits

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitIcon
import com.rohitlko.swasthly.data.habits.HabitType
import com.rohitlko.swasthly.data.habits.MAX_HABIT_AMOUNT
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.addStep
import com.rohitlko.swasthly.ui.components.TickMark
import java.time.LocalDate

/** A new icon pops in. */
@Composable
internal fun HabitIconTile(icon: HabitIcon, size: Dp, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(14.dp)) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (scaleIn(spring(0.45f, Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn()) togetherWith fadeOut()
            },
            label = "icon",
        ) {
            Icon(painterResource(it.drawable), null, Modifier.size(size * 0.54f), MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * A habit on one day. A plain habit is ticked by tapping anywhere on the row. One with a target has a button
 * that adds to the day, and tapping the text opens the exact amount. With [onOpen], tapping the text opens the
 * habit's own page instead, and only the circle or button changes the day.
 */
@Composable
internal fun HabitRow(
    habit: HabitItem,
    day: LocalDate,
    info: String,
    onSetDone: (Boolean) -> Unit,
    onSetAmount: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val details = habit.habit.details
    var isAsking by remember(day) { mutableStateOf(false) }
    val tick = Modifier.toggleable(value = habit.isDone, enabled = habit.isPlanned, role = Role.Checkbox) {
        if (it) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onSetDone(it)
    }
    val action = when {
        onOpen != null -> Modifier.clickable(
            onClickLabel = stringResource(R.string.habits_stats_open), role = Role.Button, onClick = onOpen,
        )
        details.isCounted -> Modifier.clickable(enabled = habit.isPlanned, role = Role.Button) { isAsking = true }
        else -> tick
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(action)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HabitIconTile(details.icon, 44.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(habit.name, Modifier.weight(1f, fill = false), fontWeight = FontWeight.Medium)
                if (onOpen != null) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (details.description.isNotEmpty()) {
                SmallText(details.description, maxLines = 2)
            }
            SmallText(info)
        }
        val status = when {
            habit.isDone -> HabitDay.Done
            habit.isPlanned -> HabitDay.Open
            else -> HabitDay.NotPlanned
        }
        if (details.isCounted && habit.isPlanned) {
            AmountButton(habit.habit, day, status, onSetAmount, onOpen = { isAsking = true })
        } else if (onOpen != null) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .then(tick)
                    .semantics { contentDescription = habit.name },
                contentAlignment = Alignment.Center,
            ) { TickMark(status, Modifier.size(34.dp)) }
        } else {
            TickMark(status, Modifier.size(34.dp))
        }
    }
    if (isAsking) AmountDialog(habit.habit, day, onSetAmount, onClose = { isAsking = false })
}

@Composable
private fun SmallText(text: String, maxLines: Int = Int.MAX_VALUE) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** Fills up while adding. Once the target is reached, it opens the exact amount. */
@Composable
private fun AmountButton(habit: Habit, day: LocalDate, status: HabitDay, onSetAmount: (Int) -> Unit, onOpen: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val target = habit.details.target ?: return
    val amount = habit.amountOn(day)
    val step = addStep(target)
    val isDone = status == HabitDay.Done
    val label = if (isDone) stringResource(R.string.habits_amount_change, habit.name)
    else stringResource(R.string.habits_amount_add, withUnit(step, habit.details.unit), habit.name)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                if (isDone) return@clickable onOpen()
                if (amount + step >= target) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onSetAmount((amount + step).coerceAtMost(MAX_HABIT_AMOUNT))
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        TickMark(status, Modifier.fillMaxSize(), progress = amount / target.toFloat())
        if (!isDone) {
            Text(
                "+%,d".format(step),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

@Composable
internal fun AmountDialog(habit: Habit, day: LocalDate, onSetAmount: (Int) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf(habit.amountOn(day).takeIf { it > 0 }?.toString().orEmpty()) }
    var showsError by remember { mutableStateOf(false) }
    val submit = {
        val amount = if (text.isEmpty()) 0 else text.toIntOrNull()
        if (amount != null && amount <= MAX_HABIT_AMOUNT) {
            onSetAmount(amount)
            onClose()
        } else {
            showsError = true
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(habit.name) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { new ->
                    text = new.filter { it in '0'..'9' }.take(7)
                    showsError = false
                },
                label = { Text(habit.details.unit.ifEmpty { stringResource(R.string.habits_amount_label) }) },
                supportingText = {
                    Text(
                        if (showsError) stringResource(R.string.habits_error_amount, MAX_HABIT_AMOUNT)
                        else stringResource(R.string.habits_amount_target, withUnit(habit.details.target ?: 0, habit.details.unit)),
                    )
                },
                isError = showsError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = { TextButton(submit) { Text(stringResource(R.string.profile_save)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

internal fun withUnit(amount: Int, unit: String) = "%,d %s".format(amount, unit).trim()

/** "12 of 20 pages" or "At most 2 cups". Null for a plain habit. */
@Composable
internal fun targetText(habit: Habit, day: LocalDate): String? {
    val details: HabitDetails = habit.details
    val target = details.target
    return when {
        details.type == HabitType.Quit && target == null -> stringResource(R.string.habits_quit_avoid)
        details.type == HabitType.Quit -> stringResource(R.string.habits_quit_limit, withUnit(target ?: 0, details.unit))
        target == null -> null
        else -> stringResource(R.string.habits_amount, habit.amountOn(day), withUnit(target, details.unit))
    }
}
