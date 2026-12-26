package com.rohitlko.swasthly.ui.habits

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitsRepository
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.calculateStreaks
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.shareOf
import com.rohitlko.swasthly.domain.sharedStreaks
import com.rohitlko.swasthly.domain.statusOf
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
    val id: String,
    val name: String,
    val weekdays: Set<DayOfWeek>,
    val streaks: HabitStreaks,
    /** On the day that is shown. */
    val isPlanned: Boolean,
    val isDone: Boolean,
    /** The last seven days, ending today. */
    val week: List<HabitDay> = emptyList(),
)

data class HabitsState(
    val shown: ShownDay,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val habits: List<HabitItem>? = null,
    /** For the calendar. Days without a planned habit are missing. */
    val shares: Map<LocalDate, DayShare> = emptyMap(),
    /** Of all habits together. */
    val streaks: HabitStreaks = HabitStreaks(current = 0, best = 0),
    @StringRes val error: Int? = null,
) {
    val canAdd: Boolean get() = habits != null && habits.size < MAX_HABITS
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
                        shares = calendarOf(shown.month).filter { it <= shown.today }
                            .mapNotNull { day -> habits?.shareOf(day, shown.today)?.let { day to it } }
                            .toMap(),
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

    /** Adds a habit, or changes the one with [habitId]. The form has already checked the input. */
    fun save(habitId: String?, name: String, weekdays: Set<DayOfWeek>) {
        if (habitId == null && !state.value.canAdd) return
        change { userId ->
            if (habitId == null) {
                habitsRepository.add(userId, name.trim(), weekdays)
            } else {
                habitsRepository.edit(userId, habitId, name.trim(), weekdays)
            }
        }
    }

    fun delete(habitId: String) = change { userId -> habitsRepository.delete(userId, habitId) }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!action(userId)) error.value = R.string.error_save
        }
    }
}

private fun Habit.toItem(shown: ShownDay): HabitItem {
    val today = shown.today
    val isDone = shown.day in doneDates
    return HabitItem(
        id = id,
        name = name,
        weekdays = weekdays,
        streaks = calculateStreaks(doneDates, weekdays, today),
        // Something already ticked can always be unticked, also after the weekdays changed.
        isPlanned = isDone || shown.day.dayOfWeek in weekdays,
        isDone = isDone,
        week = (6L downTo 0L).map { statusOf(today.minusDays(it), today) },
    )
}
