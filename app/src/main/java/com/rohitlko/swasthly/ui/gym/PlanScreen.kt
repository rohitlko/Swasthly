package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.bodyParts
import com.rohitlko.swasthly.domain.plannedMinutes
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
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
            WeekCard(state.week, state.today) { day = it }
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
            state.workouts.forEach { WorkoutCard(it, state.pictures, onOpen = { onOpenWorkout(it.id) }) }
            Button({ onOpenWorkout(null) }, Modifier.fillMaxWidth(), enabled = state.canAdd) {
                Text(stringResource(R.string.gym_new_workout))
            }
            if (state.ready.isNotEmpty()) SectionTitle(R.string.gym_ready_workouts)
            state.ready.forEach { WorkoutCard(it, state.pictures, onAdd = { onAddReady(it) }.takeIf { state.canAdd }) }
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

/** Workouts stand out with their body parts, rest days are slim and calm. */
@Composable
private fun WeekCard(week: Map<DayOfWeek, Workout>, today: DayOfWeek?, onChoose: (DayOfWeek) -> Unit) = AppCard {
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val scheme = MaterialTheme.colorScheme
        DayOfWeek.entries.forEach { day ->
            val workout = week[day]
            val isToday = day == today
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isToday) scheme.secondaryContainer else Color.Transparent)
                    .clickable(role = Role.Button) { onChoose(day) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    day.getDisplayName(TextStyle.SHORT, locale()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isToday) FontWeight.Black else FontWeight.Medium,
                    color = if (workout == null && !isToday) scheme.onSurfaceVariant else scheme.primary,
                    modifier = Modifier.widthIn(min = 40.dp),
                )
                if (workout == null) {
                    Text(stringResource(R.string.gym_rest_title), Modifier.weight(1f), color = scheme.onSurfaceVariant)
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        BodyPartTags(workout.exercises.bodyParts())
                    }
                }
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReadyPlanCard(plan: ReadyPlan, onUse: () -> Unit) {
    val name = stringResource(plan.title())
    val useText = stringResource(R.string.gym_use_named, name)
    val tiles = if (isDarkTheme()) DarkTiles else LightTiles
    val colors = when (plan) {
        ReadyPlan.FullBody -> tiles.weight
        ReadyPlan.UpperLower -> tiles.water
        ReadyPlan.PushPullLegs -> tiles.habits
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.gym_days_a_week, plan.days.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.content,
                )
            }
            Button(
                onUse,
                Modifier.semantics { contentDescription = useText },
                colors = ButtonDefaults.buttonColors(colors.content, colors.background),
            ) { Text(stringResource(R.string.gym_use)) }
        }
        Text(stringResource(plan.details()), style = MaterialTheme.typography.bodyMedium)
        TrainingDays(plan.days.keys, colors)
    }
}

/** M T W T F S S, with the training days filled. */
@Composable
private fun TrainingDays(days: Set<DayOfWeek>, colors: TileColors) {
    val spoken = days.sorted().map { it.getDisplayName(TextStyle.FULL, locale()) }.joinToString()
    // The circles don't grow with large text.
    val fontSize = with(LocalDensity.current) { 13.dp.toSp() }
    Row(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DayOfWeek.entries.forEach { day ->
            val isTraining = day in days
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isTraining) colors.content else Color.Transparent)
                    .border(1.dp, colors.content.copy(alpha = if (isTraining) 1f else 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, locale()),
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    color = if (isTraining) colors.background else colors.content,
                )
            }
        }
    }
}

private const val SHOWN_PICTURES = 4

@Composable
private fun WorkoutCard(
    workout: Workout,
    pictures: Map<String, List<String>>,
    onOpen: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
) {
    AppCard(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf(
                        pluralStringResource(R.plurals.gym_exercise_count, workout.exercises.size, workout.exercises.size),
                        workout.exercises.sumOf { it.sets }.let { pluralStringResource(R.plurals.gym_set_count, it, it) },
                        stringResource(R.string.gym_about_minutes, plannedMinutes(workout.exercises)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PictureRow(workout, pictures)
                BodyPartTags(workout.exercises.bodyParts())
            }
            if (onOpen != null) Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            if (onAdd != null) {
                IconAction(R.drawable.ic_add, stringResource(R.string.gym_add_named, workout.name), onAdd)
            }
        }
    }
}

/** The first exercises. The page of the workout names them all. */
@Composable
private fun PictureRow(workout: Workout, pictures: Map<String, List<String>>) = Row(
    Modifier.clearAndSetSemantics {},
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    workout.exercises.take(SHOWN_PICTURES).forEach {
        ExercisePicture(
            pictures[it.exerciseKey].orEmpty(),
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp)),
        )
    }
    val more = workout.exercises.size - SHOWN_PICTURES
    if (more > 0) {
        Text("+$more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
