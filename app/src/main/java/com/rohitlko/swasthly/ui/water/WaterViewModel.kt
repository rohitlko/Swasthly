package com.rohitlko.swasthly.ui.water

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.water.MAX_WATER_PER_DAY_ML
import com.rohitlko.swasthly.data.water.WaterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class WaterState(
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val totalMl: Int? = null,
    /** Null means the suggested goal. */
    val customGoalMl: Int? = null,
    val canUndo: Boolean = false,
    @StringRes val error: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WaterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val waterRepository: WaterRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class UserDay(val userId: String, val date: LocalDate)

    /** Drinks added since the app was opened, so they can be undone, newest last. */
    private data class Added(val day: UserDay? = null, val drinksMl: List<Int> = emptyList())

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val added = MutableStateFlow(Added())
    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<WaterState> =
        combine(authRepository.user, today) { user, date -> user?.let { UserDay(it.id, date) } }
            .distinctUntilChanged()
            .flatMapLatest { day ->
                if (day == null) return@flatMapLatest flowOf(WaterState())
                combine(
                    waterRepository.observeTotal(day.userId, day.date),
                    waterRepository.observeGoal(day.userId),
                    added,
                    error,
                ) { total, goal, added, error ->
                    WaterState(
                        isLoading = false,
                        totalMl = total,
                        customGoalMl = goal,
                        canUndo = added.day == day && added.drinksMl.isNotEmpty(),
                        error = error,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WaterState())

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        today.value = LocalDate.now(clock)
    }

    fun add(ml: Int) {
        // A new day starts from zero, so the total on screen no longer counts.
        val isSameDay = today.value == LocalDate.now(clock)
        val day = currentDay() ?: return
        val total = if (isSameDay) state.value.totalMl ?: 0 else 0
        if (total + ml > MAX_WATER_PER_DAY_ML) {
            error.value = R.string.water_error_too_much
            return
        }
        change(day, drinksOf(day) + ml, ml)
    }

    fun undo() {
        val day = currentDay() ?: return
        val drinks = drinksOf(day)
        val last = drinks.lastOrNull() ?: return
        change(day, drinks.dropLast(1), -last)
    }

    /** Null goes back to the suggested goal. */
    fun setGoal(ml: Int?) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!waterRepository.setGoal(userId, ml)) error.value = R.string.water_error_save
        }
    }

    private fun change(day: UserDay, newDrinks: List<Int>, ml: Int) {
        added.value = Added(day, newDrinks)
        error.value = null
        viewModelScope.launch {
            if (waterRepository.add(day.userId, day.date, ml)) return@launch
            // Refused, so the total didn't change. Put the undo list back in step with it.
            val drinks = drinksOf(day)
            added.value = Added(day, if (ml > 0) drinks - ml else drinks + -ml)
            error.value = R.string.water_error_save
        }
    }

    private fun drinksOf(day: UserDay) = added.value.takeIf { it.day == day }?.drinksMl.orEmpty()

    private fun currentDay(): UserDay? {
        refreshDay()
        return authRepository.user.value?.let { UserDay(it.id, today.value) }
    }
}
