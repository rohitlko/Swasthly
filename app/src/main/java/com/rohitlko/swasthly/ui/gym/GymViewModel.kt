package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.gym.ExerciseLibrary
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.planFor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class GymState(
    val today: LocalDate,
    val selected: LocalDate = today,
    val isLoading: Boolean = true,
    val hasFailed: Boolean = false,
    /** Every date of the selected month's calendar that has a plan. */
    val plans: Map<LocalDate, DayPlan> = emptyMap(),
    val workouts: List<Workout> = emptyList(),
    /** Pictures by exercise key. */
    val pictures: Map<String, List<String>> = emptyMap(),
    @StringRes val error: Int? = null,
) {
    val month: YearMonth get() = YearMonth.from(selected)
    val selectedPlan: DayPlan? get() = plans[selected]
}

private data class Loaded(
    val month: YearMonth,
    val days: List<SavedDay>?,
    val workouts: List<Workout>?,
    val schedule: List<WeekPlan>?,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GymViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val clock: Clock,
) : ViewModel() {

    private data class Dates(val today: LocalDate, val selected: LocalDate)

    private val dates = LocalDate.now(clock).let { MutableStateFlow(Dates(it, it)) }
    private val error = MutableStateFlow<Int?>(null)
    private val pictures = flow {
        emit(emptyMap())
        emit(library.all().associate { it.key to it.pictures })
    }

    val state: StateFlow<GymState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(emptyState())
                combine(observe(userId), dates, pictures, error, ::toState)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyState())

    private fun emptyState() = GymState(dates.value.today, dates.value.selected)

    private fun observe(userId: String): Flow<Loaded> {
        val days = dates.map { YearMonth.from(it.selected) }.distinctUntilChanged().flatMapLatest { month ->
            val calendar = calendarOf(month)
            gymRepository.observeDays(userId, calendar.first(), calendar.last()).map { month to it }
        }
        return combine(
            days,
            gymRepository.observeWorkouts(userId),
            gymRepository.observeSchedule(userId),
        ) { (month, days), workouts, schedule -> Loaded(month, days, workouts, schedule) }
    }

    private fun toState(loaded: Loaded, dates: Dates, pictures: Map<String, List<String>>, error: Int?): GymState {
        val (today, selected) = dates
        // Another month's days are still on their way. Showing its plan without them could hide what was done.
        val isLoading = loaded.month != YearMonth.from(selected)
        val base = GymState(today, selected, isLoading, pictures = pictures, error = error)
        if (isLoading) return base
        if (loaded.days == null || loaded.workouts == null || loaded.schedule == null) return base.copy(hasFailed = true)
        val saved = loaded.days.associateBy { it.date }
        return base.copy(
            workouts = loaded.workouts,
            plans = calendarOf(loaded.month)
                .mapNotNull { planFor(it, today, saved[it], loaded.schedule, loaded.workouts) }
                .associateBy { it.date },
        )
    }

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        val today = LocalDate.now(clock)
        val old = dates.value
        if (old.today != today) dates.value = Dates(today, if (old.selected == old.today) today else old.selected)
    }

    fun select(date: LocalDate) {
        error.value = null
        dates.value = dates.value.copy(selected = date)
    }

    fun setDone(date: LocalDate, index: Int, isDone: Boolean) = changeExercises(date) { exercises ->
        exercises.mapIndexed { i, exercise -> if (i == index) exercise.copy(isDone = isDone) else exercise }
    }

    fun setAllDone(date: LocalDate) = changeExercises(date) { exercises -> exercises.map { it.copy(isDone = true) } }

    private fun changeExercises(date: LocalDate, change: (List<DayExercise>) -> List<DayExercise>) {
        refreshDay()
        val plan = state.value.plans[date] ?: return
        // Nobody can have done a workout that is still to come.
        if (date > dates.value.today || plan.isRest) return
        save { userId ->
            gymRepository.saveDay(userId, SavedDay(date, plan.workoutId, plan.name, change(plan.exercises)))
        }
    }

    /** Only for this date. Null makes it a rest day. */
    fun chooseWorkout(date: LocalDate, workout: Workout?) = save { userId ->
        val exercises = workout?.exercises.orEmpty().map { DayExercise(it) }
        gymRepository.saveDay(userId, SavedDay(date, workout?.id, workout?.name.orEmpty(), exercises))
    }

    fun followWeeklyPlan(date: LocalDate) = save { userId -> gymRepository.deleteDay(userId, date) }

    private fun save(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!action(userId)) error.value = R.string.error_save
        }
    }
}
