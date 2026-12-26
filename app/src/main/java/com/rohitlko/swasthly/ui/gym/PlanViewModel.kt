package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.gym.ExerciseLibrary
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.data.gym.readyWorkouts
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.changedFrom
import com.rohitlko.swasthly.domain.current
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

const val MAX_WORKOUTS = 100

data class PlanState(
    val isLoading: Boolean = true,
    val hasFailed: Boolean = false,
    /** Weekdays without a workout are rest days. */
    val week: Map<DayOfWeek, Workout> = emptyMap(),
    val workouts: List<Workout> = emptyList(),
    /** Ready-made workouts the user hasn't added yet. */
    val ready: List<Workout> = emptyList(),
    val today: DayOfWeek? = null,
    /** Pictures by exercise key. */
    val pictures: Map<String, List<String>> = emptyMap(),
    @StringRes val error: Int? = null,
) {
    val canAdd: Boolean get() = !isLoading && !hasFailed && workouts.size < MAX_WORKOUTS
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val clock: Clock,
) : ViewModel() {

    private data class Loaded(val workouts: List<Workout>, val schedule: List<WeekPlan>, val ready: List<Workout>)

    /** What's on screen, kept for building the next change. */
    private var loaded: Loaded? = null
    private val error = MutableStateFlow<Int?>(null)
    private val ready = flow { emit(readyWorkouts(library.all(), clock.millis())) }
    private val pictures = flow { emit(library.all().associate { it.key to it.pictures }) }

    val state: StateFlow<PlanState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                loaded = null
                if (userId == null) return@flatMapLatest flowOf(PlanState())
                combine(
                    gymRepository.observeWorkouts(userId),
                    gymRepository.observeSchedule(userId),
                    ready,
                    pictures,
                    error,
                ) { workouts, schedule, ready, pictures, error ->
                    if (workouts == null || schedule == null) {
                        loaded = null
                        return@combine PlanState(isLoading = false, hasFailed = true)
                    }
                    loaded = Loaded(workouts, schedule, ready)
                    val byId = workouts.associateBy { it.id }
                    PlanState(
                        isLoading = false,
                        week = schedule.current(LocalDate.now(clock))
                            .mapNotNull { (day, id) -> byId[id]?.let { day to it } }
                            .toMap(),
                        workouts = workouts,
                        ready = ready.filter { it.id !in byId },
                        today = LocalDate.now(clock).dayOfWeek,
                        pictures = pictures,
                        error = error,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState())

    /** Null makes it a rest day. */
    fun setDay(day: DayOfWeek, workout: Workout?) = save { userId, loaded ->
        val today = LocalDate.now(clock)
        val existing = loaded.workouts.map { it.id }.toSet()
        // Leaves out workouts that were deleted meanwhile.
        val week = loaded.schedule.current(today).filterValues { it in existing } - day
        val changed = if (workout == null) week else week + (day to workout.id)
        gymRepository.saveSchedule(userId, loaded.schedule.changedFrom(today, changed))
    }

    /** Workouts the user already has, perhaps with their own changes, stay as they are. */
    fun use(plan: ReadyPlan) = save { userId, loaded ->
        val ids = plan.workoutIds
        val existing = loaded.workouts.map { it.id }.toSet()
        val missing = loaded.ready.filter { it.id in ids.values && it.id !in existing }
        val hasWorkouts = missing.isEmpty() || gymRepository.saveWorkouts(userId, missing)
        hasWorkouts &&
            gymRepository.saveSchedule(userId, loaded.schedule.changedFrom(LocalDate.now(clock), ids))
    }

    fun addReady(workout: Workout) = save { userId, _ -> gymRepository.saveWorkouts(userId, listOf(workout)) }

    private fun save(action: suspend (userId: String, loaded: Loaded) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        val current = loaded ?: return
        error.value = null
        viewModelScope.launch {
            if (!action(userId, current)) error.value = R.string.error_save
        }
    }
}
