package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.gym.MAX_GYM_NAME
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.domain.bodyParts
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import com.rohitlko.swasthly.ui.food.NameField
import com.rohitlko.swasthly.ui.food.NumberField
import com.rohitlko.swasthly.ui.food.askBeforeLeaving
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.poundsToKg
import com.rohitlko.swasthly.ui.profile.showWeight
import kotlin.math.roundToInt

@Composable
fun WorkoutEditorScreen(
    units: Units,
    onAddExercises: () -> Unit,
    onClose: () -> Unit,
    viewModel: WorkoutEditorViewModel,
) {
    val state = viewModel.state
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    val copyName = stringResource(R.string.gym_copy_name, state.name)
    WorkoutEditorContent(
        state = state,
        units = units,
        onNameChange = viewModel::onNameChange,
        onAddExercises = onAddExercises,
        onUpdate = viewModel::update,
        onMove = viewModel::move,
        onRemove = viewModel::remove,
        onCopy = { viewModel.makeCopy(copyName) },
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = askBeforeLeaving(state.hasChanges, onClose),
    )
}

@Composable
fun WorkoutEditorContent(
    state: WorkoutEditorState,
    units: Units,
    onNameChange: (String) -> Unit,
    onAddExercises: () -> Unit,
    onUpdate: (Int, PlannedExercise) -> Unit,
    onMove: (index: Int, by: Int) -> Unit,
    onRemove: (Int) -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by remember { mutableStateOf<Int?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    AppPage(
        title = stringResource(if (state.isEditing) R.string.gym_edit_workout else R.string.gym_new_workout),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isLoading || state.hasFailed) {
                GymNotShown(state.isLoading)
                return@Column
            }
            NameField(state.name, onNameChange, state.nameError, MAX_GYM_NAME)
            FormError(state.nameError)
            BodyPartTags(state.exercises.bodyParts())
            state.exercises.forEachIndexed { index, exercise ->
                EditableExercise(
                    exercise = exercise,
                    pictures = state.pictures[exercise.exerciseKey].orEmpty(),
                    units = units,
                    onEdit = { editing = index },
                    onMoveUp = { onMove(index, -1) }.takeIf { index > 0 },
                    onMoveDown = { onMove(index, 1) }.takeIf { index < state.exercises.lastIndex },
                    onRemove = { onRemove(index) },
                )
            }
            FilledTonalButton(onAddExercises, Modifier.fillMaxWidth(), enabled = !state.isFull) {
                Text(stringResource(R.string.gym_add_exercises))
            }
            FormError(state.exercisesError)
            FormError(state.saveError)
            SubmitButton(R.string.profile_save, isLoading = state.isSaving, onClick = onSave)
            if (state.isEditing) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onCopy, enabled = !state.isSaving) { Text(stringResource(R.string.gym_copy)) }
                    TextButton({ isDeleting = true }, enabled = !state.isSaving) {
                        Text(stringResource(R.string.food_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    editing?.let { index ->
        state.exercises.getOrNull(index)?.let { exercise ->
            TargetDialog(
                exercise = exercise,
                units = units,
                onSave = {
                    editing = null
                    onUpdate(index, it)
                },
                onDismiss = { editing = null },
            )
        }
    }
    if (isDeleting) {
        ConfirmDialog(
            title = R.string.my_food_delete_title,
            text = stringResource(R.string.gym_delete_workout_text, state.name),
            confirm = R.string.my_food_delete_confirm,
            onConfirm = {
                isDeleting = false
                onDelete()
            },
            onDismiss = { isDeleting = false },
        )
    }
}

@Composable
private fun EditableExercise(
    exercise: PlannedExercise,
    pictures: List<String>,
    units: Units,
    onEdit: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.gym_change_target), onClick = onEdit)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExercisePicture(
                pictures,
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    exercise.targetText(units),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                exercise.restSeconds?.let {
                    Text(
                        stringResource(R.string.gym_rest_between, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onEdit, Modifier.weight(1f)) {
                Text(stringResource(R.string.gym_change_target), Modifier.fillMaxWidth())
            }
            Row {
                IconAction(
                    R.drawable.ic_arrow_up,
                    stringResource(R.string.gym_move_up, exercise.name),
                    { onMoveUp?.invoke() },
                    enabled = onMoveUp != null,
                )
                IconAction(
                    R.drawable.ic_arrow_down,
                    stringResource(R.string.gym_move_down, exercise.name),
                    { onMoveDown?.invoke() },
                    enabled = onMoveDown != null,
                )
                IconAction(
                    R.drawable.ic_close,
                    stringResource(R.string.my_food_remove_named, exercise.name),
                    onRemove,
                )
            }
        }
    }
}

private val SETS = 1..20
private val REPS = 1..100
private val SECONDS = 1..14_400
private val REST_SECONDS = 0..900
private const val MAX_WEIGHT_KG = 1_000.0

/** What was typed in [TargetDialog]. */
internal data class TargetInput(
    val sets: String,
    val repsFrom: String,
    val repsTo: String,
    /** Minutes for cardio, otherwise seconds. */
    val time: String,
    val weight: String,
    val rest: String,
)

internal fun PlannedExercise.toInput(units: Units) = TargetInput(
    sets = sets.toString(),
    repsFrom = reps?.first?.toString().orEmpty(),
    repsTo = reps?.last?.toString().orEmpty(),
    time = seconds?.let { if (bodyPart == BodyPart.Cardio) secondsToMinutes(it) else it.toString() }.orEmpty(),
    weight = weightKg?.let { showWeight(it, units) }.orEmpty(),
    rest = restSeconds?.toString().orEmpty(),
)

/** Null if something is missing or out of range. Weight and rest may be empty. */
internal fun PlannedExercise.withInput(input: TargetInput, units: Units): PlannedExercise? {
    fun whole(text: String, range: IntRange) = text.trim().toIntOrNull()?.takeIf { it in range }
    val sets = whole(input.sets, SETS) ?: return null
    val rest = if (input.rest.isBlank()) null else whole(input.rest, REST_SECONDS) ?: return null
    val weight = if (input.weight.isBlank()) {
        null
    } else {
        // Keeps the exact weight if it wasn't changed.
        if (input.weight == toInput(units).weight) {
            weightKg
        } else {
            val typed = parseNumber(input.weight) ?: return null
            (if (units == Units.Metric) typed else poundsToKg(typed)).takeIf { it > 0 && it <= MAX_WEIGHT_KG }
                ?: return null
        }
    }
    val changed = copy(sets = sets, weightKg = weight, restSeconds = rest?.takeIf { it > 0 })
    if (seconds != null) {
        val typed = parseNumber(input.time) ?: return null
        val seconds = (if (bodyPart == BodyPart.Cardio) typed * 60 else typed).roundToInt()
        return changed.copy(seconds = seconds.takeIf { it in SECONDS } ?: return null)
    }
    val from = whole(input.repsFrom, REPS) ?: return null
    // Only one number means exactly that many.
    val to = if (input.repsTo.isBlank()) from else whole(input.repsTo, REPS) ?: return null
    return if (from <= to) changed.copy(reps = from..to) else null
}

@Composable
private fun TargetDialog(
    exercise: PlannedExercise,
    units: Units,
    onSave: (PlannedExercise) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(exercise.toInput(units)) }
    var hasError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NumberField(input.sets, { input = input.copy(sets = it) }, R.string.gym_label_sets)
                if (exercise.seconds != null) {
                    NumberField(
                        input.time,
                        { input = input.copy(time = it) },
                        if (exercise.bodyPart == BodyPart.Cardio) {
                            R.string.gym_label_minutes
                        } else {
                            R.string.gym_label_seconds
                        },
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            NumberField(
                                input.repsFrom,
                                { input = input.copy(repsFrom = it) },
                                R.string.gym_label_reps_from,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            NumberField(
                                input.repsTo,
                                { input = input.copy(repsTo = it) },
                                R.string.gym_label_reps_to,
                            )
                        }
                    }
                }
                NumberField(
                    input.weight,
                    { input = input.copy(weight = it) },
                    if (units == Units.Metric) R.string.gym_label_weight_kg else R.string.gym_label_weight_lb,
                )
                NumberField(input.rest, { input = input.copy(rest = it) }, R.string.gym_label_rest)
                if (hasError) FormError(R.string.gym_error_target)
            }
        },
        confirmButton = {
            TextButton({
                val changed = exercise.withInput(input, units)
                if (changed == null) hasError = true else onSave(changed)
            }) { Text(stringResource(R.string.gym_ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
