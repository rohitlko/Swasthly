package com.rohitlko.swasthly.ui.gym

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.bodyParts
import com.rohitlko.swasthly.domain.canTick
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.domain.liftedKg
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.HeroRing
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.components.pulseWhenGrowing
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightHero
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.isDarkTheme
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

/** One date's workout, with its exercises to tick off. */
@Composable
internal fun DayPanel(date: LocalDate, state: GymState, units: Units, actions: DayActions) {
    val plan = state.plans[date]
    when {
        plan == null -> NothingPlanned(actions)
        plan.isRest -> RestDay(date, state, actions)
        else -> WorkoutOfDay(plan, state, units, actions)
    }
}

@Composable
private fun NothingPlanned(actions: DayActions) = AppCard {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundIcon(R.drawable.ic_gym)
        DayTexts(R.string.gym_nothing_title, R.string.gym_nothing_text)
        Button(actions.onOpenPlan, Modifier.fillMaxWidth()) { Text(stringResource(R.string.gym_plan_week)) }
        FilledTonalButton(actions.onChooseWorkout, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.gym_choose_for_day))
        }
    }
}

/** Calm, and looks forward to the next workout. */
@Composable
private fun RestDay(date: LocalDate, state: GymState, actions: DayActions) {
    val colors = if (isDarkTheme()) DarkTiles.weight else LightTiles.weight
    val next = state.plans.values.filter { it.date > date && !it.isRest }.minByOrNull { it.date }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(colors.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🧘", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.displayMedium)
        DayTexts(R.string.gym_rest_title, R.string.gym_rest_text)
        if (next != null) {
            Text(
                stringResource(R.string.gym_next_workout, next.name, next.date.format("EEEE")),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.content,
                textAlign = TextAlign.Center,
            )
        }
        TextButton(actions.onChooseWorkout) {
            Text(stringResource(R.string.gym_choose_for_day), color = colors.content, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DayTexts(@StringRes title: Int, @StringRes text: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WorkoutOfDay(plan: DayPlan, state: GymState, units: Units, actions: DayActions) {
    val canTick = plan.date <= state.today
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WorkoutHero(plan, canTick, isToday = plan.date == state.today, units, actions)
        plan.exercises.forEachIndexed { index, exercise ->
            Entering(index + 1) {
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
        }
        if (canTick && !plan.isComplete) {
            FilledTonalButton({ actions.onAllDone(plan.date) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gym_all_done))
            }
        }
        TextButton(actions.onChooseWorkout, Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.gym_change_day))
        }
    }
}

/** The workout at a glance, with the button that starts it. */
@Composable
private fun WorkoutHero(plan: DayPlan, canTick: Boolean, isToday: Boolean, units: Units, actions: DayActions) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(heroBrush())
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        val names = @Composable { modifier: Modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(plan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                BodyPartTags(plan.bodyParts)
            }
        }
        // Large text needs the whole width.
        if (LocalDensity.current.fontScale > 1.2f) {
            DoneRing(plan, Modifier.align(Alignment.CenterHorizontally))
            names(Modifier)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                DoneRing(plan)
                names(Modifier.weight(1f))
            }
        }
        plan.shownMinutes?.let { HeroNumbers(plan, it, units) { minutes -> actions.onSetMinutes(plan.date, minutes) } }
        val next = plan.nextExercise
        when {
            next == null -> Tag(stringResource(R.string.gym_complete), isAccent = true)
            canTick -> Button(
                onClick = { actions.onLog(plan.date, next.exercise.exerciseKey) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(Color.White, LightHero.bottom),
            ) {
                Text(
                    stringResource(
                        when {
                            !isToday -> R.string.gym_log_title
                            plan.isStarted -> R.string.gym_continue
                            else -> R.string.gym_start
                        },
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun DoneRing(plan: DayPlan, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.gym_progress, plan.doneCount, plan.exercises.size)
    HeroRing(
        plan.doneCount / plan.exercises.size.toFloat(),
        modifier
            .size(116.dp)
            .clearAndSetSemantics { text = AnnotatedString(spoken) },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                countingTo(plan.doneCount, startsAtZero = true).toString(),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.pulseWhenGrowing(plan.doneCount),
            )
            Text(stringResource(R.string.home_of, plan.exercises.size.toString()), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Time, calories and weight lifted, once something is done. */
@Composable
private fun HeroNumbers(plan: DayPlan, minutes: Int, units: Units, onSetMinutes: (Int?) -> Unit) {
    var isEditing by remember { mutableStateOf(false) }
    val change = stringResource(R.string.gym_change_time)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Color.White.copy(alpha = 0.12f))
            .height(IntrinsicSize.Min),
    ) {
        HeroNumber(
            countingTo(minutes, startsAtZero = true), R.string.gym_stat_minutes,
            Modifier
                .fillMaxHeight()
                .clickable(onClickLabel = change, role = Role.Button) { isEditing = true },
            icon = R.drawable.ic_edit,
        )
        plan.calories?.let { HeroNumber(countingTo(it, startsAtZero = true), R.string.gym_stat_calories) }
        val lifted = liftedKg(plan.exercises)
        if (lifted > 0) HeroNumber(countingTo(liftedNumber(lifted, units), startsAtZero = true), units.liftedText())
    }
    if (isEditing) {
        TimeDialog(
            minutes = minutes,
            onSave = {
                isEditing = false
                onSetMinutes(it)
            },
            onDismiss = { isEditing = false },
        )
    }
}

@Composable
private fun RowScope.HeroNumber(value: Int, @StringRes name: Int, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) =
    Column(
        modifier
            .weight(1f)
            // Read out as one item.
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.calories_number, value),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(14.dp))
        }
        Text(stringResource(name), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }

@StringRes
internal fun Units.liftedText(): Int = if (this == Units.Metric) R.string.gym_stat_kg else R.string.gym_stat_lb

@Composable
private fun ExerciseCard(
    exercise: DayExercise,
    pictures: List<String>,
    units: Units,
    onOpen: () -> Unit,
    onSetDone: ((Boolean) -> Unit)?,
) = AppCard {
    Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    .size(88.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val part = exercise.exercise.bodyPart
                Text(
                    stringResource(part.text()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = part.group().colors().content,
                )
                Text(
                    exercise.exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    exercise.exercise.targetText(units),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (exercise.sets.isNotEmpty()) SetChips(exercise, units)
            }
        }
        if (onSetDone != null) DoneTick(exercise, onSetDone)
    }
}

/** The sets that were done, and an empty chip for each one that's left. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetChips(exercise: DayExercise, units: Units) {
    val scheme = MaterialTheme.colorScheme
    val spoken = exercise.sets.summary(units)
    val left = if (exercise.isDone) 0 else (exercise.exercise.sets - exercise.sets.size).coerceAtLeast(0)
    FlowRow(
        Modifier
            .padding(top = 2.dp)
            .clearAndSetSemantics { text = AnnotatedString(spoken) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val style = MaterialTheme.typography.labelMedium
        exercise.sets.forEach {
            Text(
                it.shortText(units),
                style = style,
                color = scheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        repeat(left) {
            Text(
                "–",
                style = style,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .border(1.dp, scheme.outline, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun DoneTick(exercise: DayExercise, onChange: (Boolean) -> Unit) {
    val description = stringResource(R.string.gym_done_named, exercise.exercise.name)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = exercise.isDone, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        TickMark(
            if (exercise.isDone) HabitDay.Done else HabitDay.Open,
            Modifier.size(34.dp),
            progress = exercise.sets.size / exercise.exercise.sets.coerceAtLeast(1).toFloat(),
        )
    }
}
