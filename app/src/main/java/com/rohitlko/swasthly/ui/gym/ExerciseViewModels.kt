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
import com.rohitlko.swasthly.data.gym.OWN_PREFIX
import com.rohitlko.swasthly.data.gym.matching
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.Session
import com.rohitlko.swasthly.domain.sessionsOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class ExercisesState(
    val isLoading: Boolean = true,
    val query: String = "",
    val bodyParts: Set<BodyPart> = emptySet(),
    val equipment: Equipment? = null,
    val results: List<Exercise> = emptyList(),
    @StringRes val error: Int? = null,
)

@HiltViewModel
class ExercisesViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val clock: Clock,
) : ViewModel() {

    private var builtIn: List<Exercise> = emptyList()
    private var own: List<Exercise> = emptyList()

    var state by mutableStateOf(ExercisesState())
        private set

    init {
        viewModelScope.launch {
            builtIn = library.all()
            showResults(state.copy(isLoading = false))
        }
        viewModelScope.launch {
            val userId = authRepository.user.value?.id ?: return@launch
            gymRepository.observeOwnExercises(userId).collect { exercises ->
                own = exercises.orEmpty()
                showResults(state.copy(error = R.string.gym_error_own.takeIf { exercises == null }))
            }
        }
    }

    fun onQueryChange(query: String) = showResults(state.copy(query = query))

    fun toggle(bodyPart: BodyPart) = showResults(
        state.copy(bodyParts = state.bodyParts.run { if (bodyPart in this) minus(bodyPart) else plus(bodyPart) }),
    )

    fun setEquipment(equipment: Equipment?) = showResults(state.copy(equipment = equipment))

    private fun showResults(next: ExercisesState) {
        // The user's own exercises come first.
        state = next.copy(results = (own + builtIn).matching(next.query, next.bodyParts, next.equipment))
    }

    fun addOwn(name: String, bodyPart: BodyPart, isTimed: Boolean) {
        val userId = authRepository.user.value?.id ?: return
        viewModelScope.launch {
            val exercise = Exercise(OWN_PREFIX, name.trim(), bodyPart, isTimed = isTimed)
            val saved = gymRepository.saveOwnExercise(userId, exercise, clock.millis())
            state = state.copy(error = R.string.error_save.takeUnless { saved })
        }
    }
}

/** The user's earlier sets of one exercise. Null while loading, or if it couldn't be loaded. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExerciseHistoryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    authRepository: AuthRepository,
    gymRepository: GymRepository,
    clock: Clock,
) : ViewModel() {

    private val key: String = savedState.get<String>(ARG_EXERCISE).orEmpty()

    val sessions: StateFlow<List<Session>?> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(null)
                gymRepository.observeRecentDays(userId, LocalDate.now(clock)).map { it?.sessionsOf(key) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

data class ExerciseState(
    val isLoading: Boolean = true,
    /** Null while loading, or if it no longer exists. */
    val exercise: Exercise? = null,
    @StringRes val error: Int? = null,
    val isDeleted: Boolean = false,
) {
    val isOwn: Boolean get() = exercise?.key?.startsWith(OWN_PREFIX) == true
}

@HiltViewModel
class ExerciseViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val clock: Clock,
) : ViewModel() {

    private val key: String = savedState.get<String>(ARG_EXERCISE).orEmpty()

    var state by mutableStateOf(ExerciseState())
        private set

    init {
        viewModelScope.launch { state = ExerciseState(isLoading = false, exercise = find()) }
    }

    private suspend fun find(): Exercise? {
        if (!key.startsWith(OWN_PREFIX)) return library.all().find { it.key == key }
        val userId = authRepository.user.value?.id ?: return null
        return gymRepository.observeOwnExercises(userId).first()?.find { it.key == key }
    }

    fun change(name: String, bodyPart: BodyPart, isTimed: Boolean) {
        val changed = state.exercise?.copy(name = name.trim(), bodyPart = bodyPart, isTimed = isTimed) ?: return
        save({ gymRepository.saveOwnExercise(it, changed, clock.millis()) }) { copy(exercise = changed) }
    }

    fun delete() = save({ gymRepository.deleteOwnExercise(it, key) }) { copy(isDeleted = true) }

    private fun save(action: suspend (userId: String) -> Boolean, onSaved: ExerciseState.() -> ExerciseState) {
        val userId = authRepository.user.value?.id ?: return
        viewModelScope.launch {
            state = if (action(userId)) state.copy(error = null).onSaved() else state.copy(error = R.string.error_save)
        }
    }
}
