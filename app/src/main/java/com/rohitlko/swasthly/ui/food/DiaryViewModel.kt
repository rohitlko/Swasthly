package com.rohitlko.swasthly.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.total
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
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class DiaryState(
    val today: LocalDate,
    val day: LocalDate = today,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val entries: List<FoodEntry>? = null,
) {
    val total: Nutrients get() = entries.orEmpty().map { it.nutrients }.total()
}

/** One day of food. Home always shows today, while the diary can move to earlier days. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val foodLogRepository: FoodLogRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class Days(val today: LocalDate, /** Null follows today. */ val chosen: LocalDate?) {
        val shown get() = chosen ?: today
    }

    private val days = MutableStateFlow(Days(LocalDate.now(clock), chosen = null))

    val state: StateFlow<DiaryState> =
        combine(authRepository.user.map { it?.id }, days, ::Pair)
            .distinctUntilChanged()
            .flatMapLatest { (userId, days) ->
                val loading = DiaryState(days.today, days.shown)
                if (userId == null) return@flatMapLatest flowOf(loading)
                foodLogRepository.observeDay(userId, days.shown)
                    .map { loading.copy(isLoading = false, entries = it) }
                    .onStart { emit(loading) }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                DiaryState(days.value.today),
            )

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        days.value = days.value.copy(today = LocalDate.now(clock))
    }

    fun previousDay() = show(days.value.shown.minusDays(1))

    fun nextDay() = show(days.value.shown.plusDays(1))

    private fun show(day: LocalDate) {
        val today = LocalDate.now(clock)
        days.value = Days(today, day.takeIf { it < today })
    }

    fun suggestedMeal(): Meal = Meal.suggestedAt(LocalTime.now(clock))
}
