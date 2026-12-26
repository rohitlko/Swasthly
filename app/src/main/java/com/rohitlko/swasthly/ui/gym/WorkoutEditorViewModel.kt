package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.gym.ExerciseLibrary
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.gym.MAX_GYM_NAME
import com.rohitlko.swasthly.data.gym.MAX_WORKOUT_EXERCISES
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.withUsualTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class WorkoutEditorState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
    val name: String = "",
    val exercises: List<PlannedExercise> = emptyList(),
    val pictures: Map<String, List<String>> = emptyMap(),
    val hasChanges: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val exercisesError: Int? = null,
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    val isFull: Boolean get() = exercises.size >= MAX_WORKOUT_EXERCISES
}

@HiltViewModel
class WorkoutEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val clock: Clock,
) : ViewModel() {

    private val workoutId: String? = savedState[ARG_WORKOUT]
    private var original: Workout? = null

    var state by mutableStateOf(WorkoutEditorState(isEditing = workoutId != null, isLoading = workoutId != null))
        private set

    init {
        viewModelScope.launch {
            state = state.copy(pictures = library.all().associate { it.key to it.pictures })
        }
        if (workoutId != null) viewModelScope.launch { load(workoutId) }
    }

    private suspend fun load(id: String) {
        val userId = authRepository.user.value?.id ?: return
        val workout = gymRepository.observeWorkouts(userId).first()?.find { it.id == id }
        original = workout
        state = state.copy(
            isLoading = false,
            hasFailed = workout == null,
            name = workout?.name.orEmpty(),
            exercises = workout?.exercises.orEmpty(),
        )
    }

    fun onNameChange(name: String) {
        state = state.copy(name = name.take(MAX_GYM_NAME), hasChanges = true, nameError = null)
    }

    /** Adds the exercise, or takes it out if it's already in. */
    fun toggle(exercise: Exercise) {
        val others = state.exercises.filter { it.exerciseKey != exercise.key }
        if (others.size < state.exercises.size) {
            setExercises(others)
        } else if (!state.isFull) {
            setExercises(others + exercise.withUsualTarget())
        }
    }

    fun update(index: Int, exercise: PlannedExercise) =
        setExercises(state.exercises.mapIndexed { i, old -> if (i == index) exercise else old })

    fun remove(index: Int) = setExercises(state.exercises.filterIndexed { i, _ -> i != index })

    /** [by] is -1 for up and 1 for down. */
    fun move(index: Int, by: Int) {
        val target = index + by
        if (index !in state.exercises.indices || target !in state.exercises.indices) return
        setExercises(state.exercises.toMutableList().apply { add(target, removeAt(index)) })
    }

    private fun setExercises(exercises: List<PlannedExercise>) {
        state = state.copy(exercises = exercises, hasChanges = true, exercisesError = null)
    }

    /** Carries on as a new workout. The first one stays as it was last saved. */
    fun makeCopy(copyName: String) {
        original = null
        state = state.copy(isEditing = false, name = copyName.take(MAX_GYM_NAME), hasChanges = true)
    }

    fun save() {
        val nameError = R.string.my_food_error_name.takeIf { state.name.isBlank() }
        val exercisesError = R.string.gym_error_no_exercises.takeIf { state.exercises.isEmpty() }
        state = state.copy(nameError = nameError, exercisesError = exercisesError)
        if (nameError != null || exercisesError != null) return
        val workout = Workout(
            id = original?.id.orEmpty(),
            name = state.name.trim(),
            exercises = state.exercises,
            createdAtMillis = original?.createdAtMillis ?: clock.millis(),
        )
        change { userId -> gymRepository.saveWorkouts(userId, listOf(workout)) }
    }

    fun delete() {
        val id = original?.id ?: return
        change { userId -> gymRepository.deleteWorkout(userId, id) }
    }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        if (state.isSaving) return
        state = state.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            val saved = action(userId)
            state = state.copy(
                isSaving = false,
                isDone = saved,
                saveError = R.string.error_save.takeUnless { saved },
            )
        }
    }
}
