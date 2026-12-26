package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.RoundIcon
import java.time.LocalDate

/** What the user can do with a date. */
class DayActions(
    val onSetDone: (LocalDate, index: Int, isDone: Boolean) -> Unit,
    val onAllDone: (LocalDate) -> Unit,
    val onChooseWorkout: () -> Unit,
    val onOpenPlan: () -> Unit,
    /** Shows how to do it. */
    val onOpenExercise: (key: String) -> Unit,
    val onLog: (LocalDate, key: String) -> Unit,
    val onSetMinutes: (LocalDate, Int?) -> Unit,
)

/** The selected date's workout, with its exercises to tick off. */
@Composable
internal fun DayPanel(state: GymState, units: Units, actions: DayActions) {
    val plan = state.selectedPlan
    when {
        plan == null -> EmptyDay(
            title = R.string.gym_nothing_title,
            text = R.string.gym_nothing_text,
            actions = actions,
            offersPlan = true,
        )
        plan.isRest -> EmptyDay(R.string.gym_rest_title, R.string.gym_rest_text, actions, offersPlan = false)
        else -> WorkoutOfDay(plan, state, units, actions)
    }
}

@Composable
private fun EmptyDay(title: Int, text: Int, actions: DayActions, offersPlan: Boolean) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RoundIcon(R.drawable.ic_gym)
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (offersPlan) {
                Button(actions.onOpenPlan, Modifier.fillMaxWidth()) { Text(stringResource(R.string.gym_plan_week)) }
            }
            FilledTonalButton(actions.onChooseWorkout, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gym_choose_for_day))
            }
        }
    }
}

@Composable
private fun WorkoutOfDay(plan: DayPlan, state: GymState, units: Units, actions: DayActions) {
    val canTick = plan.date <= state.today
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard(isHighlighted = true) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    plan.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                BodyPartTags(plan.bodyParts)
                if (canTick) WorkoutProgress(plan)
                WorkoutNumbers(plan) { actions.onSetMinutes(plan.date, it) }
            }
        }
        if (canTick && !plan.isComplete) {
            Text(
                stringResource(R.string.gym_tap_to_log),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        plan.exercises.forEachIndexed { index, exercise ->
            ExerciseCard(
                exercise = exercise,
                pictures = state.pictures[exercise.exercise.exerciseKey].orEmpty(),
                units = units,
                onOpen = {
                    val key = exercise.exercise.exerciseKey
                    if (canTick) actions.onLog(plan.date, key) else actions.onOpenExercise(key)
                },
                onSetDone = if (canTick) { done -> actions.onSetDone(plan.date, index, done) } else null,
            )
        }
        if (canTick && !plan.isComplete) {
            Button({ actions.onAllDone(plan.date) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gym_all_done))
            }
        }
        TextButton(actions.onChooseWorkout, Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.gym_change_day))
        }
    }
}

@Composable
internal fun WorkoutProgress(plan: DayPlan) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
            progress = { plan.doneCount.toFloat() / plan.exercises.size },
            modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surface,
        )
        Text(
            text = if (plan.isComplete) {
                stringResource(R.string.gym_complete)
            } else {
                stringResource(R.string.gym_progress, plan.doneCount, plan.exercises.size)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ExerciseCard(
    exercise: DayExercise,
    pictures: List<String>,
    units: Units,
    onOpen: () -> Unit,
    onSetDone: ((Boolean) -> Unit)?,
) {
    AppCard {
        Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExercisePicture(
                    pictures,
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        exercise.exercise.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        exercise.exercise.targetText(units),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (exercise.sets.isNotEmpty()) {
                        Text(
                            exercise.sets.summary(units),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (onSetDone != null) DoneTick(exercise.exercise.name, exercise.isDone, onSetDone)
        }
    }
}

@Composable
private fun DoneTick(name: String, isDone: Boolean, onChange: (Boolean) -> Unit) {
    val description = stringResource(R.string.gym_done_named, name)
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = isDone, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDone) scheme.primary else Color.Transparent,
            contentColor = scheme.onPrimary,
            border = if (isDone) null else BorderStroke(2.dp, scheme.outline),
            modifier = Modifier.size(30.dp),
        ) {
            if (isDone) Icon(painterResource(R.drawable.ic_check), null, Modifier.padding(5.dp))
        }
    }
}
