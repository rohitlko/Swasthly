package com.rohitlko.swasthly.ui.habits

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitsRepository
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.calculateStreaks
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
    val isPlannedToday: Boolean,
    val isDoneToday: Boolean,
    val isPlannedYesterday: Boolean,
    val isDoneYesterday: Boolean,
    /** The last seven days, ending today. */
    val week: List<HabitDay> = emptyList(),
)

data class HabitsState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val habits: List<HabitItem>? = null,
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

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<HabitsState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(HabitsState(today.value))
                combine(habitsRepository.observe(userId), today, error) { habits, today, error ->
                    HabitsState(
                        today = today,
                        isLoading = false,
                        habits = habits?.map { it.toItem(today) },
                        error = error,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsState(today.value))

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        today.value = LocalDate.now(clock)
    }

    /** [day] is the date shown on screen, which may have become yesterday if midnight just passed. */
    fun setDone(habitId: String, day: LocalDate, isDone: Boolean) {
        refreshDay()
        if (day !in today.value.minusDays(1)..today.value) return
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

private fun Habit.toItem(today: LocalDate): HabitItem {
    val yesterday = today.minusDays(1)
    return HabitItem(
        id = id,
        name = name,
        weekdays = weekdays,
        streaks = calculateStreaks(doneDates, weekdays, today),
        isPlannedToday = today.dayOfWeek in weekdays,
        isDoneToday = today in doneDates,
        isPlannedYesterday = yesterday.dayOfWeek in weekdays,
        isDoneYesterday = yesterday in doneDates,
        week = (6L downTo 0L).map { statusOf(today.minusDays(it), today) },
    )
}
