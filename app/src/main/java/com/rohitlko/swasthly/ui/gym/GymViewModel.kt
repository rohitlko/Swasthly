package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.gym.ExerciseLibrary
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WORKOUT_MINUTES
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.planFor
import com.rohitlko.swasthly.domain.withSet
import com.rohitlko.swasthly.domain.withSetChanged
import com.rohitlko.swasthly.domain.workoutCalories
import com.rohitlko.swasthly.reminders.RestAlert
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import javax.inject.Inject

/** A rest between sets that is counting down. */
data class Rest(val endsAtMillis: Long, val seconds: Int)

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
    val rest: Rest? = null,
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
    /** Null if the profile isn't there yet. */
    val weightKg: Double?,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GymViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val gymRepository: GymRepository,
    private val library: ExerciseLibrary,
    private val profileRepository: ProfileRepository,
    private val restAlert: RestAlert,
    private val clock: Clock,
) : ViewModel() {

    private data class Dates(val today: LocalDate, val selected: LocalDate)

    private val dates = LocalDate.now(clock).let { MutableStateFlow(Dates(it, it)) }
    private val error = MutableStateFlow<Int?>(null)
    private val rest = MutableStateFlow<Rest?>(null)

    /** The latest one, so saving doesn't have to wait for it. */
    private var weightKg: Double? = null
    private val exercises = flow {
        emit(emptyMap())
        emit(library.all().associateBy { it.key })
    }

    val state: StateFlow<GymState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(emptyState())
                combine(observe(userId), dates, exercises, rest, error, ::toState)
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
            weight(userId),
        ) { (month, days), workouts, schedule, weight -> Loaded(month, days, workouts, schedule, weight) }
    }

    private fun weight(userId: String): Flow<Double?> =
        profileRepository.observe(userId).map { (it as? ProfileStatus.Found)?.profile?.weightKg }.distinctUntilChanged()

    private fun toState(
        loaded: Loaded,
        dates: Dates,
        exercises: Map<String, Exercise>,
        rest: Rest?,
        error: Int?,
    ): GymState {
        weightKg = loaded.weightKg
        val (today, selected) = dates
        // Another month's days are still on their way. Showing its plan without them could hide what was done.
        val isLoading = loaded.month != YearMonth.from(selected)
        val base = GymState(today, selected, isLoading, pictures = exercises.mapValues { it.value.pictures }, rest = rest, error = error)
        if (isLoading) return base
        if (loaded.days == null || loaded.workouts == null || loaded.schedule == null) return base.copy(hasFailed = true)
        val saved = loaded.days.associateBy { it.date }
        return base.copy(
            workouts = loaded.workouts,
            plans = calendarOf(loaded.month)
                .mapNotNull { planFor(it, today, saved[it], loaded.schedule, loaded.workouts) }
                // Days from before calories were saved.
                .map { it.copy(calories = it.calories ?: calories(it.exercises, it.minutes, loaded.weightKg, exercises)) }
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

    /** Adds a set. During today's workout, a rest starts after it. */
    fun logSet(date: LocalDate, exerciseKey: String, set: LoggedSet) {
        val plan = state.value.plans[date] ?: return
        val isNow = isNow(date)
        changeExercise(date, exerciseKey) { it.withSet(set.copy(atMillis = clock.millis().takeIf { isNow })) }
        val changed = plan.exercises.map { if (it.exercise.exerciseKey == exerciseKey) it.withSet(set) else it }
        val restSeconds = changed.find { it.exercise.exerciseKey == exerciseKey }?.exercise?.restSeconds
        rest.value = if (isNow && restSeconds != null && changed.any { !it.isDone }) {
            Rest(clock.millis() + restSeconds * 1000L, restSeconds)
        } else {
            null
        }
        restAlert.set(rest.value?.endsAtMillis)
    }

    /** Null removes the set. */
    fun changeSet(date: LocalDate, exerciseKey: String, index: Int, set: LoggedSet?) =
        changeExercise(date, exerciseKey) { it.withSetChanged(index, set?.copy(atMillis = it.sets.getOrNull(index)?.atMillis)) }

    private fun changeExercise(date: LocalDate, key: String, change: (DayExercise) -> DayExercise) =
        changeExercises(date) { exercises -> exercises.map { if (it.exercise.exerciseKey == key) change(it) else it } }

    /** Null goes back to the measured time. */
    fun setMinutes(date: LocalDate, minutes: Int?) {
        val plan = state.value.plans[date] ?: return
        saveDay(plan.copy(minutes = minutes?.coerceIn(WORKOUT_MINUTES)))
    }

    /** A workout may go on a little after midnight. */
    private fun isNow(date: LocalDate): Boolean {
        val now = LocalDateTime.now(clock)
        return date == now.toLocalDate() || date == now.minusHours(4).toLocalDate()
    }

    fun addRest(seconds: Int) {
        rest.update { it?.copy(it.endsAtMillis + seconds * 1000L, it.seconds + seconds) }
        restAlert.set(rest.value?.endsAtMillis)
    }

    fun skipRest() {
        rest.value = null
        restAlert.set(null)
    }

    /** The time is up. The signal comes from [RestAlert], also with the phone locked. */
    fun finishRest() {
        rest.value = null
    }

    private fun changeExercises(date: LocalDate, change: (List<DayExercise>) -> List<DayExercise>) {
        val plan = state.value.plans[date] ?: return
        saveDay(plan.copy(exercises = change(plan.exercises)))
    }

    private fun saveDay(plan: DayPlan) {
        // Nobody can have done a workout that is still to come.
        if (plan.date > LocalDate.now(clock) || plan.isRest) return
        // Without anything done, there's no workout time to keep.
        val minutes = plan.minutes.takeIf { plan.isStarted }
        save { userId ->
            val calories = calories(
                plan.exercises,
                minutes,
                weightKg ?: weight(userId).first(),
                library.all().associateBy { it.key },
            )
            gymRepository.saveDay(
                userId,
                SavedDay(plan.date, plan.workoutId, plan.name, plan.exercises, minutes, calories),
            )
        }
    }

    private fun calories(
        done: List<DayExercise>,
        minutes: Int?,
        weightKg: Double?,
        exercises: Map<String, Exercise>,
    ): Int? {
        if (weightKg == null) return null
        return workoutCalories(done, minutes, weightKg, exercises.mapNotNull { (key, it) -> it.met?.let { met -> key to met } }.toMap())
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
