package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.gym.MAX_GYM_NAME
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.Session
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.food.ConfirmDialog
import com.rohitlko.swasthly.ui.food.NameField

/** How to do an exercise. */
@Composable
fun ExerciseScreen(
    units: Units,
    onBack: () -> Unit,
    viewModel: ExerciseViewModel = hiltViewModel(),
    historyViewModel: ExerciseHistoryViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val sessions by historyViewModel.sessions.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onBack() }
    ExerciseContent(state, sessions.orEmpty(), units, viewModel::change, viewModel::delete, onBack)
}

@Composable
fun ExerciseContent(
    state: ExerciseState,
    sessions: List<Session>,
    units: Units,
    onChange: (name: String, BodyPart, isTimed: Boolean) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var isEditing by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    val exercise = state.exercise
    AppPage(stringResource(R.string.gym_exercise), onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (exercise == null) {
                if (state.isLoading) GymNotShown(isLoading = true) else Text(stringResource(R.string.gym_exercise_gone))
                return@Column
            }
            ExercisePicture(
                exercise.pictures,
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .aspectRatio(if (exercise.pictures.isEmpty()) 2f else 1f)
                    .clip(CardShape),
                isMoving = true,
            )
            Text(exercise.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BodyPartTags(listOf(exercise.bodyPart))
                Tag(stringResource(exercise.equipment?.text() ?: R.string.gym_yours))
            }
            FormError(state.error)
            if (state.isOwn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ isEditing = true }) { Text(stringResource(R.string.gym_edit)) }
                    TextButton({ isDeleting = true }) {
                        Text(stringResource(R.string.food_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                History(sessions, units)
                return@Column
            }
            Instructions(exercise)
            History(sessions, units)
            Text(
                stringResource(R.string.gym_not_advice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExerciseCredit()
        }
    }
    if (isEditing) {
        OwnExerciseDialog(
            exercise = exercise,
            onSave = { name, bodyPart, isTimed ->
                isEditing = false
                onChange(name, bodyPart, isTimed)
            },
            onDismiss = { isEditing = false },
        )
    }
    if (isDeleting) {
        ConfirmDialog(
            title = R.string.my_food_delete_title,
            text = stringResource(R.string.gym_delete_exercise_text, exercise?.name.orEmpty()),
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
private fun Instructions(exercise: Exercise) {
    if (exercise.muscles.isNotEmpty()) {
        SectionTitle(R.string.gym_muscles)
        Text(exercise.muscles.joinToString().replaceFirstChar { it.uppercase() })
        if (exercise.otherMuscles.isNotEmpty()) {
            Text(
                stringResource(R.string.gym_other_muscles, exercise.otherMuscles.joinToString()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (exercise.steps.isNotEmpty()) {
        SectionTitle(R.string.gym_steps)
        exercise.steps.forEachIndexed { index, step -> Step(index + 1, step) }
    }
    if (exercise.tips.isNotEmpty()) {
        SectionTitle(R.string.gym_tips)
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                exercise.tips.forEach { Point("•", it) }
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String) = AppCard {
    Row(
        // Read out as one item.
        Modifier
            .semantics(mergeDescendants = true) {}
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Text(text, Modifier.weight(1f))
    }
}

@Composable
private fun Point(mark: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            mark,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.widthIn(min = 16.dp),
        )
        Text(text, Modifier.weight(1f))
    }
}

/** RepDB's licence requires this link. */
@Composable
internal fun ExerciseCredit(modifier: Modifier = Modifier) {
    val credit = stringResource(R.string.gym_credit)
    val style = SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://repdb.co", TextLinkStyles(style))) { append(credit) }
        },
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

/** Adds an exercise of the user's own, or changes one. */
@Composable
internal fun OwnExerciseDialog(
    exercise: Exercise?,
    onSave: (name: String, BodyPart, isTimed: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(exercise?.name.orEmpty()) }
    var bodyPart by remember { mutableStateOf(exercise?.bodyPart) }
    var isTimed by remember { mutableStateOf(exercise?.isTimed ?: false) }
    var hasTried by remember { mutableStateOf(false) }
    val nameError = R.string.my_food_error_name.takeIf { hasTried && name.isBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gym_own_exercise)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NameField(name, { name = it }, nameError, MAX_GYM_NAME)
                FormError(nameError)
                Text(stringResource(R.string.gym_body_part), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyPart.entries.forEach { part ->
                        FilterChip(part == bodyPart, { bodyPart = part }, { Text(stringResource(part.text())) })
                    }
                }
                if (hasTried && bodyPart == null) FormError(R.string.gym_error_body_part)
                Text(stringResource(R.string.gym_counted_in), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!isTimed, { isTimed = false }, { Text(stringResource(R.string.gym_counted_reps)) })
                    FilterChip(isTimed, { isTimed = true }, { Text(stringResource(R.string.gym_counted_time)) })
                }
            }
        },
        confirmButton = {
            TextButton({
                hasTried = true
                val part = bodyPart
                if (name.isNotBlank() && part != null) onSave(name, part, isTimed)
            }) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
