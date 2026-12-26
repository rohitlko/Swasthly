package com.rohitlko.swasthly.ui.water

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.water.MAX_WATER_PER_DAY_ML
import com.rohitlko.swasthly.data.water.WaterRepository
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.calendarOf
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class WaterState(
    val shown: ShownDay,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val totalMl: Int? = null,
    /** Null means the suggested goal. */
    val customGoalMl: Int? = null,
    val canUndo: Boolean = false,
    @StringRes val error: Int? = null,
)

/** For the calendar and the last seven days. */
data class WaterDays(
    /** Days with a drink, from every month opened so far, so a month sliding away keeps its rings. */
    val totals: Map<LocalDate, Int> = emptyMap(),
    /** Both are about the newest month. */
    val isLoading: Boolean = true,
    val hasFailed: Boolean = false,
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

    private val shown = MutableStateFlow(ShownDay(LocalDate.now(clock)))
    private val added = MutableStateFlow(Added())
    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<WaterState> =
        combine(authRepository.user, shown) { user, shown -> user?.id to shown.day }
            .distinctUntilChanged()
            .flatMapLatest { (userId, date) ->
                if (userId == null) return@flatMapLatest flowOf(WaterState(shown.value))
                val day = UserDay(userId, date)
                combine(
                    waterRepository.observeTotal(day.userId, day.date),
                    waterRepository.observeGoal(day.userId),
                    added,
                    error,
                ) { total, goal, added, error ->
                    WaterState(
                        shown = shown.value,
                        isLoading = false,
                        totalMl = total,
                        customGoalMl = goal,
                        canUndo = added.day == day && added.drinksMl.isNotEmpty(),
                        error = error,
                    )
                }.onStart { emit(WaterState(shown.value)) }
            }
            // Browsing the calendar changes the month, but not the day.
            .combine(shown) { state, shown -> if (state.shown.day == shown.day) state.copy(shown = shown) else state }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WaterState(shown.value))

    /** The calendar's month. Like [week], only loaded while the water page is open. */
    val month: StateFlow<WaterDays> = daysOf { it.month }

    /** The month of the chosen day, with the six days before it. */
    val week: StateFlow<WaterDays> = daysOf { YearMonth.from(it.day) }

    /** Asks for the same days for the same month, so Firestore reads them only once. */
    private fun daysOf(monthOf: (ShownDay) -> YearMonth): StateFlow<WaterDays> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(WaterDays())
                shown.map(monthOf)
                    .distinctUntilChanged()
                    .flatMapLatest { month ->
                        val calendar = calendarOf(month)
                        val first = minOf(calendar.first(), month.atDay(1).minusDays(6))
                        val last = calendar.last()
                        waterRepository.observeTotals(userId, first, last)
                            .map { totals ->
                                { days: WaterDays ->
                                    if (totals == null) days.copy(isLoading = false, hasFailed = true)
                                    else WaterDays(days.totals.filterKeys { it !in first..last } + totals, isLoading = false)
                                }
                            }
                            .onStart { emit { it.copy(isLoading = true, hasFailed = false) } }
                    }
                    .scan(WaterDays()) { days, change -> change(days) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WaterDays())

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        shown.update { it.copy(today = LocalDate.now(clock)) }
    }

    fun choose(day: LocalDate) {
        error.value = null
        shown.update { it.choose(day) }
    }

    fun moveMonth(by: Long) = shown.update { it.moveMonth(by) }

    fun add(ml: Int) {
        val day = currentDay() ?: return
        val total = totalOf(day) ?: 0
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

    /** Corrects the day's total. */
    fun setTotal(ml: Int) {
        val day = currentDay() ?: return
        val total = totalOf(day) ?: return
        if (ml !in 0..MAX_WATER_PER_DAY_ML || ml == total) return
        added.value = Added(day)
        error.value = null
        viewModelScope.launch {
            if (!waterRepository.add(day.userId, day.date, ml - total)) error.value = R.string.error_save
        }
    }

    /** Null goes back to the suggested goal. */
    fun setGoal(ml: Int?) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!waterRepository.setGoal(userId, ml)) error.value = R.string.error_save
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
            error.value = R.string.error_save
        }
    }

    /** After midnight, the total on screen can still be the one of the day before. It doesn't count then. */
    private fun totalOf(day: UserDay) = state.value.takeIf { it.shown.day == day.date }?.totalMl

    private fun drinksOf(day: UserDay) = added.value.takeIf { it.day == day }?.drinksMl.orEmpty()

    private fun currentDay(): UserDay? {
        refreshDay()
        return authRepository.user.value?.let { UserDay(it.id, shown.value.day) }
    }
}
