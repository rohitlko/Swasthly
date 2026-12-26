package com.rohitlko.swasthly.ui.habits

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitsRepository
import com.rohitlko.swasthly.data.habits.MAX_HABIT_AMOUNT
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.calculateStreaks
import com.rohitlko.swasthly.domain.canTick
import com.rohitlko.swasthly.domain.shareOf
import com.rohitlko.swasthly.domain.sharedStreaks
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

const val MAX_HABITS = 20

data class HabitItem(
    val habit: Habit,
    val streaks: HabitStreaks,
    /** On the day that is shown. */
    val isPlanned: Boolean,
    val isDone: Boolean,
) {
    val id: String get() = habit.id
    val name: String get() = habit.name
    val weekdays: Set<DayOfWeek> get() = habit.weekdays
}

data class HabitsState(
    val shown: ShownDay,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val habits: List<HabitItem>? = null,
    /** Of all habits together. */
    val streaks: HabitStreaks = HabitStreaks(current = 0, best = 0),
    @StringRes val error: Int? = null,
) {
    val canAdd: Boolean get() = habits != null && habits.size < MAX_HABITS

    /** For the calendar: null in the future, or when nothing was planned. */
    fun shareOf(day: LocalDate): DayShare? =
        if (day > shown.today) null else habits?.map { it.habit }?.shareOf(day, shown.today)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val habitsRepository: HabitsRepository,
    private val clock: Clock,
) : ViewModel() {

    private val shown = MutableStateFlow(ShownDay(LocalDate.now(clock)))
    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<HabitsState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(HabitsState(shown.value))
                combine(habitsRepository.observe(userId), shown, error) { habits, shown, error ->
                    HabitsState(
                        shown = shown,
                        isLoading = false,
                        habits = habits?.map { it.toItem(shown) },
                        streaks = habits.orEmpty().sharedStreaks(shown.today),
                        error = error,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsState(shown.value))

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        shown.update { it.copy(today = LocalDate.now(clock)) }
    }

    fun choose(day: LocalDate) = shown.update { it.choose(day) }

    fun moveMonth(by: Long) = shown.update { it.moveMonth(by) }

    /** [day] is the date shown on screen, which may have become yesterday if midnight just passed. */
    fun setDone(habitId: String, day: LocalDate, isDone: Boolean) {
        refreshDay()
        if (day > shown.value.today) return
        change { userId -> habitsRepository.setDone(userId, habitId, day, isDone) }
    }

    /** For a habit with a target: how much was done that day in total. */
    fun setAmount(habitId: String, day: LocalDate, amount: Int) {
        refreshDay()
        val target = find(habitId)?.details?.target ?: return
        if (day > shown.value.today || amount !in 0..MAX_HABIT_AMOUNT) return
        change { userId -> habitsRepository.setAmount(userId, habitId, day, amount, amount >= target) }
    }

    /** Adds a habit, or changes the one with [habitId]. The form has already checked the input. */
    fun save(habitId: String?, details: HabitDetails) {
        if (habitId == null) {
            if (state.value.canAdd) change { userId -> habitsRepository.add(userId, details) }
            return
        }
        refreshDay()
        val today = shown.value.today
        val amount = find(habitId)?.amounts?.get(today)
        change { userId ->
            // A new target counts from today on. The days before keep their result.
            habitsRepository.edit(userId, habitId, details) && (
                amount == null || !details.isCounted ||
                    habitsRepository.setAmount(userId, habitId, today, amount, amount >= details.target!!)
                )
        }
    }

    private fun find(habitId: String): Habit? = state.value.habits?.find { it.id == habitId }?.habit

    fun delete(habitId: String) = change { userId -> habitsRepository.delete(userId, habitId) }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!action(userId)) error.value = R.string.error_save
        }
    }
}

private fun Habit.toItem(shown: ShownDay) = HabitItem(
    habit = this,
    streaks = calculateStreaks(doneDates, weekdays, shown.today),
    isPlanned = canTick(shown.day, shown.today),
    isDone = shown.day in doneDates,
)
