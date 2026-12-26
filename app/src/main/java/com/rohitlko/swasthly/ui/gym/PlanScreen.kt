package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.bodyParts
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import java.time.DayOfWeek
import java.time.format.TextStyle

/** The repeating week, ready-made plans, and the user's workouts. */
@Composable
fun PlanScreen(
    onOpenWorkout: (id: String?) -> Unit,
    onBack: () -> Unit,
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlanContent(state, viewModel::setDay, viewModel::use, viewModel::addReady, onOpenWorkout, onBack)
}

@Composable
fun PlanContent(
    state: PlanState,
    onSetDay: (DayOfWeek, Workout?) -> Unit,
    onUse: (ReadyPlan) -> Unit,
    onAddReady: (Workout) -> Unit,
    onOpenWorkout: (id: String?) -> Unit,
    onBack: () -> Unit,
) {
    var day by remember { mutableStateOf<DayOfWeek?>(null) }
    var replacing by remember { mutableStateOf<ReadyPlan?>(null) }
    AppPage(stringResource(R.string.gym_plan_title), onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isLoading || state.hasFailed) {
                GymNotShown(state.isLoading)
                return@Column
            }
            FormError(state.error)
            SectionTitle(R.string.gym_my_week)
            WeekCard(state.week) { day = it }
            SectionTitle(R.string.gym_ready_plans)
            ReadyPlan.entries.forEach { plan ->
                ReadyPlanCard(plan) { if (state.week.isEmpty()) onUse(plan) else replacing = plan }
            }
            Text(
                stringResource(R.string.gym_not_advice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionTitle(R.string.gym_my_workouts)
            state.workouts.forEach { WorkoutCard(it, onOpen = { onOpenWorkout(it.id) }) }
            Button({ onOpenWorkout(null) }, Modifier.fillMaxWidth(), enabled = state.canAdd) {
                Text(stringResource(R.string.gym_new_workout))
            }
            if (state.ready.isNotEmpty()) SectionTitle(R.string.gym_ready_workouts)
            state.ready.forEach { WorkoutCard(it, onAdd = { onAddReady(it) }.takeIf { state.canAdd }) }
        }
    }
    day?.let { chosen ->
        WorkoutSheet(
            workouts = state.workouts,
            onChoose = {
                day = null
                onSetDay(chosen, it)
            },
            onFollowPlan = null,
            onOpenPlan = null,
            onDismiss = { day = null },
        )
    }
    replacing?.let { plan ->
        ConfirmDialog(
            title = R.string.gym_replace_title,
            text = stringResource(R.string.gym_replace_text),
            confirm = R.string.gym_replace,
            onConfirm = {
                replacing = null
                onUse(plan)
            },
            onDismiss = { replacing = null },
        )
    }
}

@Composable
private fun WeekCard(week: Map<DayOfWeek, Workout>, onChoose: (DayOfWeek) -> Unit) {
    AppCard {
        DayOfWeek.entries.forEach { day ->
            val workout = week[day]
            if (day != DayOfWeek.MONDAY) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChoose(day) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    day.getDisplayName(TextStyle.SHORT, locale()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(44.dp),
                )
                Text(
                    workout?.name ?: stringResource(R.string.gym_rest_title),
                    color = MaterialTheme.colorScheme.run { if (workout == null) onSurfaceVariant else onSurface },
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReadyPlanCard(plan: ReadyPlan, onUse: () -> Unit) {
    val name = stringResource(plan.title())
    val useText = stringResource(R.string.gym_use_named, name)
    AppCard {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.gym_days_a_week, plan.days.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    stringResource(plan.details()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onUse, Modifier.semantics { contentDescription = useText }) {
                Text(stringResource(R.string.gym_use))
            }
        }
    }
}

@Composable
private fun WorkoutCard(workout: Workout, onOpen: (() -> Unit)? = null, onAdd: (() -> Unit)? = null) {
    AppCard(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    pluralStringResource(
                        R.plurals.gym_exercise_count,
                        workout.exercises.size,
                        workout.exercises.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BodyPartTags(workout.exercises.bodyParts())
            }
            if (onOpen != null) Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            if (onAdd != null) {
                IconAction(R.drawable.ic_add, stringResource(R.string.gym_add_named, workout.name), onAdd)
            }
        }
    }
}

@StringRes
private fun ReadyPlan.title(): Int = when (this) {
    ReadyPlan.FullBody -> R.string.gym_plan_full_body
    ReadyPlan.UpperLower -> R.string.gym_plan_upper_lower
    ReadyPlan.PushPullLegs -> R.string.gym_plan_ppl
}

@StringRes
private fun ReadyPlan.details(): Int = when (this) {
    ReadyPlan.FullBody -> R.string.gym_plan_full_body_text
    ReadyPlan.UpperLower -> R.string.gym_plan_upper_lower_text
    ReadyPlan.PushPullLegs -> R.string.gym_plan_ppl_text
}
