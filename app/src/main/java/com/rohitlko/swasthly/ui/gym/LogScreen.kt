package com.rohitlko.swasthly.ui.gym

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.ExerciseProgress
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.MAX_LOGGED_SETS
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.domain.ProgressMeasure
import com.rohitlko.swasthly.domain.Session
import com.rohitlko.swasthly.domain.bestSet
import com.rohitlko.swasthly.domain.isBetterThan
import com.rohitlko.swasthly.domain.newBest
import com.rohitlko.swasthly.domain.nextSet
import com.rohitlko.swasthly.domain.progress
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.Confetti
import com.rohitlko.swasthly.ui.components.Stepper
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.isTyping
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.poundsToKg
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.progress.WeightChart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Logs what was really done of one exercise. */
@Composable
fun LogScreen(
    date: LocalDate,
    exerciseKey: String,
    units: Units,
    onOpenExercise: (key: String) -> Unit,
    onNext: (LocalDate, key: String) -> Unit,
    onBack: () -> Unit,
    viewModel: GymViewModel,
    historyViewModel: ExerciseHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sessions by historyViewModel.sessions.collectAsStateWithLifecycle()
    // Android may have closed the app meanwhile, and the calendar then starts at today.
    LaunchedEffect(date) { viewModel.select(date) }
    LogContent(
        state = state,
        date = date,
        exerciseKey = exerciseKey,
        sessions = sessions,
        units = units,
        onLog = { viewModel.logSet(date, exerciseKey, it) },
        onChange = { index, set -> viewModel.changeSet(date, exerciseKey, index, set) },
        onAddRest = viewModel::addRest,
        onSkipRest = viewModel::skipRest,
        onRestOver = viewModel::finishRest,
        onOpenExercise = { onOpenExercise(exerciseKey) },
        onNext = { onNext(date, it) },
        onBack = onBack,
    )
}

@Composable
fun LogContent(
    state: GymState,
    date: LocalDate,
    exerciseKey: String,
    /** Null while loading. */
    sessions: List<Session>?,
    units: Units,
    onLog: (LoggedSet) -> Unit,
    /** Null removes the set. */
    onChange: (index: Int, LoggedSet?) -> Unit,
    onAddRest: (seconds: Int) -> Unit,
    onSkipRest: () -> Unit,
    onRestOver: () -> Unit,
    onOpenExercise: () -> Unit,
    onNext: (key: String) -> Unit,
    onBack: () -> Unit,
) {
    var editing by remember { mutableStateOf<Int?>(null) }
    val plan = state.plans[date]
    val exercise = plan?.exercises?.find { it.exercise.exerciseKey == exerciseKey }
    val earlier = sessions?.filter { it.date < date }
    AppPage(
        title = stringResource(R.string.gym_log_title),
        onBack = onBack,
        actions = { TextButton(onOpenExercise) { Text(stringResource(R.string.gym_how_to)) } },
        bottomBar = { RestBar(state.rest, onAddRest, onSkipRest, onRestOver) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (exercise == null) {
                    GymNotShown(state.isLoading)
                    return@Column
                }
                val best = earlier?.let { newBest(exercise.sets, it) }
                Header(exercise, state.pictures[exerciseKey].orEmpty(), earlier, best, units, isSmall = isTyping() || state.rest != null)
                FormError(state.error)
                SetCircles(exercise, units) { editing = it }
                if (exercise.isDone) {
                    val next = plan.exercises.run {
                        val index = indexOf(exercise)
                        // The next one in the list, else one that was skipped.
                        (drop(index + 1) + take(index)).find { !it.isDone }?.exercise
                    }
                    AllSetsDone(next, state.pictures[next?.exerciseKey].orEmpty(), units) { next?.let { onNext(it.exerciseKey) } }
                }
                if (exercise.sets.size < MAX_LOGGED_SETS) NextSet(exercise, earlier, units, onLog)
                History(earlier.orEmpty(), units, showsBest = false)
            }
            Confetti(newBests(exercise?.sets.orEmpty(), earlier), Modifier.matchParentSize())
        }
    }
    val index = editing
    val set = index?.let { exercise?.sets?.getOrNull(it) }
    if (exercise != null && index != null && set != null) {
        SetDialog(
            number = index + 1,
            exercise = exercise,
            set = set,
            units = units,
            onChange = {
                editing = null
                onChange(index, it)
            },
            onDismiss = { editing = null },
        )
    }
}

/** Goes up with every new best. Taking a set away again isn't one. */
@Composable
private fun newBests(sets: List<LoggedSet>, earlier: List<Session>?): Int {
    var count by remember { mutableIntStateOf(0) }
    val best = earlier?.let { newBest(sets, it) }
    val before = remember(earlier) { arrayOf(best, sets.size) }
    LaunchedEffect(best, sets.size) {
        val old = before[0] as LoggedSet?
        if (best != null && sets.size > before[1] as Int && (old == null || best.isBetterThan(old))) count++
        before[0] = best
        before[1] = sets.size
    }
    return count
}

@Composable
private fun Header(
    exercise: DayExercise,
    pictures: List<String>,
    earlier: List<Session>?,
    newBest: LoggedSet?,
    units: Units,
    /** Makes room for the keyboard or the rest timer. */
    isSmall: Boolean,
) {
    val height by animateDpAsState(
        if (isSmall) 112.dp else 240.dp, spring(0.8f, Spring.StiffnessMediumLow), label = "picture",
    )
    ExercisePicture(
        pictures,
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(28.dp)),
        isMoving = true,
        isWide = true,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BodyPartTags(listOf(exercise.exercise.bodyPart))
        Text(exercise.exercise.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.gym_target, exercise.exercise.targetText(units)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val best = earlier?.bestSet()
        when {
            earlier == null -> Unit
            best == null -> Text(stringResource(R.string.gym_first_time), color = MaterialTheme.colorScheme.onSurfaceVariant)
            newBest != null -> Tag(stringResource(R.string.gym_new_best, newBest.text(units)), isAccent = true)
            else -> Text(
                stringResource(R.string.gym_best, best.text(units)),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Done sets have a tick and what was done, the current one stands out, the others are empty. */
@Composable
private fun SetCircles(exercise: DayExercise, units: Units, onEdit: (Int) -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    val done = exercise.sets.size
    repeat(maxOf(exercise.exercise.sets, done)) { index ->
        val set = exercise.sets.getOrNull(index)
        val isCurrent = index == done && !exercise.isDone
        val spoken = if (set != null) {
            stringResource(R.string.gym_set_spoken, index + 1, set.text(units))
        } else {
            stringResource(R.string.gym_set_open, index + 1)
        }
        val change = stringResource(R.string.gym_edit_set, index + 1)
        Column(
            Modifier
                .widthIn(min = 64.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = set != null, onClickLabel = change, role = Role.Button) { onEdit(index) }
                .semantics { contentDescription = spoken }
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (set != null) {
                    TickMark(HabitDay.Done, Modifier.fillMaxSize())
                } else {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isCurrent) colors.primaryContainer else Color.Transparent)
                            .border(if (isCurrent) 3.dp else 1.5.dp, if (isCurrent) colors.primary else colors.outline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        )
                    }
                }
            }
            if (set != null) {
                Text(set.shortText(units), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Leads to the next exercise, if there is one. */
@Composable
private fun AllSetsDone(next: PlannedExercise?, pictures: List<String>, units: Units, onNext: () -> Unit) = AppCard {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.gym_sets_complete),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (next == null) return@Column
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseSummary(pictures, next.bodyPart, next.name, next.targetText(units))
        }
        Button(
            onNext,
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.gym_next_exercise, next.name), textAlign = TextAlign.Center)
        }
    }
}

/** The same set of last time, with an arrow once the new numbers beat it. */
@Composable
private fun LastTime(session: Session, number: Int, typed: LoggedSet?, units: Units) {
    val index = (number - 1).coerceAtMost(session.sets.lastIndex)
    val set = session.sets[index]
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.gym_last_time, session.date.shortText(), index + 1, set.text(units)),
            style = MaterialTheme.typography.bodyMedium,
        )
        AnimatedVisibility(typed != null && typed.isBetterThan(set)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_arrow_up), contentDescription = null, Modifier.size(18.dp))
                Text(
                    stringResource(R.string.gym_more_than_last),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LocalDate.shortText(): String = format(DateTimeFormatter.ofPattern("d MMM", locale()))

/** What was typed for a set. */
internal data class SetInput(
    /** Repetitions, or minutes for cardio, or seconds. */
    val amount: String,
    val weight: String,
)

private fun DayExercise.isInMinutes() = exercise.seconds != null && exercise.bodyPart == BodyPart.Cardio

internal fun DayExercise.toInput(set: LoggedSet, units: Units) = SetInput(
    amount = set.seconds?.let { if (isInMinutes()) secondsToMinutes(it) else it.toString() }
        ?: set.reps?.toString().orEmpty(),
    weight = set.weightKg?.let { showWeight(it, units) }.orEmpty(),
)

private val LOGGED_REPS = 1..1_000
private val LOGGED_SECONDS = 1..14_400
private const val MAX_LOGGED_WEIGHT_KG = 1_000.0

/** Null if something is missing or out of range. [shown] is the set the numbers came from. */
internal fun DayExercise.readSet(input: SetInput, shown: LoggedSet, units: Units): LoggedSet? {
    val original = toInput(shown, units)
    val weight = when {
        input.weight.isBlank() -> null
        // Keeps the exact weight if it wasn't changed.
        input.weight == original.weight -> shown.weightKg
        else -> {
            val typed = parseNumber(input.weight) ?: return null
            val kg = if (units == Units.Metric) typed else poundsToKg(typed)
            if (kg !in 0.0..MAX_LOGGED_WEIGHT_KG) return null
            kg.takeIf { it > 0 }
        }
    }
    if (exercise.seconds == null) {
        val reps = input.amount.trim().toIntOrNull()?.takeIf { it in LOGGED_REPS } ?: return null
        return LoggedSet(reps, null, weight)
    }
    if (input.amount == original.amount && shown.seconds != null) return LoggedSet(null, shown.seconds, weight)
    val typed = parseNumber(input.amount) ?: return null
    val seconds = (if (isInMinutes()) typed * 60 else typed).roundToInt().takeIf { it in LOGGED_SECONDS }
    return seconds?.let { LoggedSet(null, it, weight) }
}

@Composable
private fun NextSet(exercise: DayExercise, earlier: List<Session>?, units: Units, onLog: (LoggedSet) -> Unit) {
    val lastTime = earlier?.firstOrNull()
    val suggested = exercise.nextSet(lastTime)
    // Filled in again after each set, and once the last time is known.
    var input by rememberSaveable(
        exercise.sets.size, lastTime?.date, units,
        saver = listSaver(
            save = { listOf(it.value.amount, it.value.weight) },
            restore = { mutableStateOf(SetInput(it[0], it[1])) },
        ),
    ) { mutableStateOf(exercise.toInput(suggested, units)) }
    var hasError by remember(exercise.sets.size) { mutableStateOf(false) }
    val number = exercise.sets.size + 1
    AppCard(isHighlighted = !exercise.isDone) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = if (number <= exercise.exercise.sets) {
                    stringResource(R.string.gym_set_of, number, exercise.exercise.sets)
                } else {
                    stringResource(R.string.gym_set_number, number)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (lastTime != null) LastTime(lastTime, number, exercise.readSet(input, suggested, units), units)
            SetFields(exercise, input, units) {
                input = it
                hasError = false
            }
            if (hasError) FormError(R.string.gym_error_set)
            Button(
                onClick = {
                    val set = exercise.readSet(input, suggested, units)
                    if (set == null) hasError = true else onLog(set)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
            ) {
                Text(stringResource(R.string.gym_log_set), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SetFields(exercise: DayExercise, input: SetInput, units: Units, onChange: (SetInput) -> Unit) {
    val isTimed = exercise.exercise.seconds != null
    Stepper(
        label = stringResource(
            when {
                !isTimed -> R.string.gym_label_reps
                exercise.isInMinutes() -> R.string.gym_label_minutes
                else -> R.string.gym_label_seconds
            },
        ),
        value = input.amount,
        step = if (isTimed && !exercise.isInMinutes()) 5.0 else 1.0,
        lowest = 1.0,
        onChange = { onChange(input.copy(amount = it)) },
    )
    Stepper(
        label = stringResource(if (units == Units.Metric) R.string.gym_set_weight_kg else R.string.gym_set_weight_lb),
        value = input.weight,
        // The smallest usual change of a barbell.
        step = if (units == Units.Metric) 2.5 else 5.0,
        lowest = 0.0,
        onChange = { onChange(input.copy(weight = it)) },
    )
}

@Composable
private fun SetDialog(
    number: Int,
    exercise: DayExercise,
    set: LoggedSet,
    units: Units,
    onChange: (LoggedSet?) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(exercise.toInput(set, units)) }
    var hasError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gym_set_number, number)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SetFields(exercise, input, units) { input = it }
                if (hasError) FormError(R.string.gym_error_set)
            }
        },
        confirmButton = {
            TextButton({
                val changed = exercise.readSet(input, set, units)
                if (changed == null) hasError = true else onChange(changed)
            }) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = {
            TextButton({ onChange(null) }) {
                Text(stringResource(R.string.food_delete), color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

/** Earlier workouts with this exercise, newest first, and how the best set changed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun History(sessions: List<Session>, units: Units, showsBest: Boolean = true) {
    if (sessions.isEmpty()) return
    SectionTitle(R.string.gym_history)
    sessions.bestSet()?.takeIf { showsBest }?.let {
        Text(
            stringResource(R.string.gym_best, it.text(units)),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
    val progress = remember(sessions) { sessions.progress() }
    if (progress.values.size > 1) ProgressCard(progress, units)
    AppCard {
        sessions.forEachIndexed { index, session ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            val spoken = session.sets.summary(units)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    session.date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale())),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) { session.sets.forEach { SetChip(it, units) } }
            }
        }
    }
}

/** More dots than this would touch each other. */
private const val MAX_CHART_WORKOUTS = 20

@Composable
private fun ProgressCard(progress: ExerciseProgress, units: Units) = AppCard {
    val points = progress.values.takeLast(MAX_CHART_WORKOUTS)
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val isWeight = progress.measure == ProgressMeasure.Weight
    val title = stringResource(
        when (progress.measure) {
            ProgressMeasure.Weight -> R.string.gym_chart_weight
            ProgressMeasure.Reps -> R.string.gym_chart_reps
            ProgressMeasure.Seconds -> R.string.gym_chart_seconds
        },
    )
    val unit = stringResource(units.weightUnit())
    val number = { value: Double -> if (isWeight) showWeight(value, units) else formatNumber(value) }
    val withUnit = { value: Double -> if (isWeight) "${number(value)} $unit" else number(value) }
    val shown = points.mapIndexed { index, (_, value) ->
        index to if (isWeight && units != Units.Metric) kgToPounds(value) else value
    }
    val dates = points.map { (date, _) -> date.shortText() }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        WeightChart(
            dots = shown,
            trend = shown,
            labels = dates.mapIndexed { index, date -> date.takeIf { index == 0 || index == dates.lastIndex } },
            target = null,
            selected = selected,
            selectedText = selected?.let { "${withUnit(points[it].second)}\n${dates[it]}" },
            onSelect = { selected = it },
            tickText = ::formatNumber,
            description = stringResource(
                R.string.gym_chart_spoken, title, withUnit(points.first().second), dates.first(),
                withUnit(points.last().second), dates.last(),
            ),
            height = 170.dp,
        )
    }
}
