package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage

/** Choosing exercises for a workout. */
class ExercisePicking(
    val chosen: Set<String>,
    val canAddMore: Boolean,
    val onToggle: (Exercise) -> Unit,
)

@Composable
fun ExercisesScreen(
    /** Null when only looking around. */
    picking: ExercisePicking?,
    onOpen: (key: String) -> Unit,
    onBack: () -> Unit,
    viewModel: ExercisesViewModel = hiltViewModel(),
) {
    ExercisesContent(
        state = viewModel.state,
        picking = picking,
        onQueryChange = viewModel::onQueryChange,
        onToggleBodyPart = viewModel::toggle,
        onEquipmentChange = viewModel::setEquipment,
        onAddOwn = viewModel::addOwn,
        onOpen = onOpen,
        onBack = onBack,
    )
}

@Composable
fun ExercisesContent(
    state: ExercisesState,
    picking: ExercisePicking?,
    onQueryChange: (String) -> Unit,
    onToggleBodyPart: (BodyPart) -> Unit,
    onEquipmentChange: (Equipment?) -> Unit,
    onAddOwn: (name: String, BodyPart, isTimed: Boolean) -> Unit,
    onOpen: (key: String) -> Unit,
    onBack: () -> Unit,
) {
    var isAdding by remember { mutableStateOf(false) }
    AppPage(
        title = stringResource(if (picking == null) R.string.gym_exercises else R.string.gym_add_exercises),
        onBack = onBack,
        actions = { TextButton({ isAdding = true }) { Text(stringResource(R.string.gym_own_exercise)) } },
        bottomBar = {
            if (picking != null) {
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.gym_picked, picking.chosen.size))
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { onQueryChange(it.take(60)) },
                placeholder = { Text(stringResource(R.string.gym_search)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            ChipRow {
                BodyPart.entries.forEach { part ->
                    val colors = part.group().colors()
                    FilterChip(
                        selected = part in state.bodyParts,
                        onClick = { onToggleBodyPart(part) },
                        label = { Text(stringResource(part.text())) },
                        // Selected ones have the colours the other way round, so they can't be missed.
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.background,
                            labelColor = colors.content,
                            selectedContainerColor = colors.content,
                            selectedLabelColor = colors.background,
                        ),
                        border = null,
                    )
                }
            }
            ChipRow {
                Equipment.entries.forEach { equipment ->
                    val isSelected = equipment == state.equipment
                    FilterChip(
                        selected = isSelected,
                        onClick = { onEquipmentChange(equipment.takeUnless { isSelected }) },
                        label = { Text(stringResource(equipment.text())) },
                    )
                }
            }
            FormError(state.error)
            Results(state, picking, onOpen)
        }
    }
    if (isAdding) {
        OwnExerciseDialog(
            exercise = null,
            onSave = { name, bodyPart, isTimed ->
                isAdding = false
                onAddOwn(name, bodyPart, isTimed)
            },
            onDismiss = { isAdding = false },
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun Results(state: ExercisesState, picking: ExercisePicking?, onOpen: (key: String) -> Unit) {
    if (state.isLoading) {
        GymNotShown(isLoading = true)
        return
    }
    // A new search starts at the top, but coming back from an exercise keeps the place.
    val listState = rememberSaveable(
        state.query, state.bodyParts, state.equipment,
        saver = LazyListState.Saver,
    ) { LazyListState() }
    LazyColumn(
        Modifier.fillMaxSize(),
        listState,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.results.isEmpty()) {
            item { Text(stringResource(R.string.gym_no_exercises), Modifier.padding(24.dp)) }
        }
        items(state.results, key = { it.key }) { ExerciseRow(it, picking, onOpen = { onOpen(it.key) }) }
        item { ExerciseCredit() }
    }
}

@Composable
private fun ExerciseRow(exercise: Exercise, picking: ExercisePicking?, onOpen: () -> Unit) = AppCard(onClick = onOpen) {
    Row(
        modifier = Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseSummary(
            exercise.pictures, exercise.bodyPart, exercise.name,
            stringResource(exercise.equipment?.text() ?: R.string.gym_yours),
        )
        if (picking != null) {
            val isChosen = exercise.key in picking.chosen
            val description = stringResource(R.string.gym_add_named, exercise.name)
            FilledTonalIconToggleButton(
                checked = isChosen,
                onCheckedChange = { picking.onToggle(exercise) },
                enabled = isChosen || picking.canAddMore,
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Icon(painterResource(if (isChosen) R.drawable.ic_check else R.drawable.ic_add), null)
            }
        }
    }
}
