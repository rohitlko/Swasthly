package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.MAX_LOGGED_SETS
import com.rohitlko.swasthly.domain.Session
import com.rohitlko.swasthly.domain.bestSet
import com.rohitlko.swasthly.domain.nextSet
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.poundsToKg
import com.rohitlko.swasthly.ui.profile.showWeight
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
        onEndRest = viewModel::endRest,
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
    onEndRest: () -> Unit,
    onOpenExercise: () -> Unit,
    onNext: (key: String) -> Unit,
    onBack: () -> Unit,
) {
    var editing by remember { mutableStateOf<Int?>(null) }
    val plan = state.plans[date]
    val exercise = plan?.exercises?.find { it.exercise.exerciseKey == exerciseKey }
    val earlier = sessions?.filter { it.date < date }
    GymPage(
        title = stringResource(R.string.gym_log_title),
        onBack = onBack,
        actions = { TextButton(onOpenExercise) { Text(stringResource(R.string.gym_how_to)) } },
        bottomBar = { RestBar(state.rest, onAddRest, onEndRest) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (exercise == null) {
                GymNotShown(state.isLoading)
                return@Column
            }
            Header(exercise, state.pictures[exerciseKey].orEmpty(), earlier, units)
            FormError(state.error)
            if (exercise.sets.size < MAX_LOGGED_SETS) NextSet(exercise, earlier, units, onLog)
            if (exercise.isDone) {
                Text(
                    stringResource(R.string.gym_sets_complete),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                val next = plan.exercises.run {
                    val index = indexOf(exercise)
                    // The next one in the list, else one that was skipped.
                    (drop(index + 1) + take(index)).find { !it.isDone }?.exercise
                }
                if (next != null) {
                    FilledTonalButton({ onNext(next.exerciseKey) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.gym_next_exercise, next.name))
                    }
                }
            }
            if (exercise.sets.isNotEmpty()) {
                SectionTitle(R.string.gym_logged_sets)
                LoggedSets(exercise.sets, units) { editing = it }
            }
            History(earlier.orEmpty(), units, showsBest = false)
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

@Composable
private fun Header(exercise: DayExercise, pictures: List<String>, earlier: List<Session>?, units: Units) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        ExercisePicture(
            pictures,
            Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(18.dp)),
            isMoving = true,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                exercise.exercise.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.gym_target, exercise.exercise.targetText(units)))
        }
    }
    if (earlier == null) return
    val last = earlier.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (last == null) {
                stringResource(R.string.gym_first_time)
            } else {
                stringResource(R.string.gym_last_time, last.date.shortText(), last.sets.summary(units))
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        earlier.bestSet()?.let {
            Text(
                stringResource(R.string.gym_best, it.text(units)),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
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
    AppCard(isHighlighted = true) {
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
                    .height(56.dp),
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

/** A number with big buttons, for use in the middle of a workout. */
@Composable
private fun Stepper(label: String, value: String, step: Double, lowest: Double, onChange: (String) -> Unit) {
    fun change(by: Double) {
        val next = ((parseNumber(value) ?: 0.0) + by).coerceIn(lowest, 9_999.0)
        onChange(if (next == 0.0) "" else formatNumber(next))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton({ change(-step) }, Modifier.size(56.dp)) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.gym_less, label))
        }
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.take(6)) },
            label = { Text(label) },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton({ change(step) }, Modifier.size(56.dp)) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.gym_more, label))
        }
    }
}

@Composable
private fun LoggedSets(sets: List<LoggedSet>, units: Units, onEdit: (Int) -> Unit) {
    AppCard {
        sets.forEachIndexed { index, set ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.gym_edit_set, index + 1)) { onEdit(index) }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${index + 1}",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(set.text(units), Modifier.weight(1f))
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

/** Earlier workouts with this exercise, newest first. */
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
    AppCard {
        sessions.forEachIndexed { index, session ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Text(
                    session.date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale())),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(session.sets.summary(units))
            }
        }
    }
}
