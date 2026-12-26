package com.rohitlko.swasthly.ui.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.OpeningCardTitle
import com.rohitlko.swasthly.ui.components.TickMark
import java.time.LocalDate

/** Today's habits, shown on Home. */
@Composable
fun HabitsSection(onOpenHabits: () -> Unit, viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    HabitsCard(state, onSetDone = viewModel::setDone, onOpenHabits = onOpenHabits)
}

@Composable
fun HabitsCard(
    state: HabitsState,
    onSetDone: (habitId: String, day: LocalDate, isDone: Boolean) -> Unit,
    onOpenHabits: () -> Unit,
) {
    AppCard(onClick = onOpenHabits) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OpeningCardTitle(R.string.habits_today_title)
            val habits = state.habits
            if (habits == null) {
                HabitsNotShown(state.isLoading)
                return@Column
            }
            val planned = habits.filter { it.isPlanned }
            if (planned.isEmpty()) {
                Text(
                    text = stringResource(
                        if (habits.isEmpty()) R.string.habits_empty else R.string.habits_none_today,
                    ),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            planned.forEach { habit ->
                TickRow(
                    title = habit.name,
                    subtitle = streakText(habit.streaks),
                    isDone = habit.isDone,
                    onChange = { onSetDone(habit.id, state.shown.day, it) },
                )
            }
            FormError(state.error)
            if (habits.isEmpty()) TextButton(onOpenHabits) { Text(stringResource(R.string.habits_add)) }
        }
    }
}

@Composable
internal fun HabitsNotShown(isLoading: Boolean) {
    if (isLoading) {
        LinearProgressIndicator(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        )
    } else {
        FormError(R.string.habits_error_load)
    }
}

/** The whole row can be tapped, not just the box. */
@Composable
internal fun TickRow(
    title: String,
    subtitle: String?,
    isDone: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = isDone, enabled = enabled, role = Role.Checkbox) {
                if (it) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onChange(it)
            }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val status = when {
            isDone -> HabitDay.Done
            enabled -> HabitDay.Open
            else -> HabitDay.NotPlanned
        }
        TickMark(status, Modifier.size(30.dp))
        Column {
            Text(title)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun streakText(streaks: HabitStreaks): String = when {
    streaks.current > 0 ->
        pluralStringResource(R.plurals.habits_streak, streaks.current, streaks.current, streaks.best)
    streaks.best > 0 -> stringResource(R.string.habits_no_streak, streaks.best)
    else -> stringResource(R.string.habits_new)
}
