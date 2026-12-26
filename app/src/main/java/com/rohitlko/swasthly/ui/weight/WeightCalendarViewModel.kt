package com.rohitlko.swasthly.ui.weight

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.follows
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class WeightCalendarState(
    val today: LocalDate,
    val month: YearMonth,
    val isLoading: Boolean = true,
    /** In kg. Null while loading, or if loading failed. */
    val weights: Map<LocalDate, Double>? = null,
    @StringRes val error: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeightCalendarViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repository: WeightRepository,
    private val clock: Clock,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val error = MutableStateFlow<Int?>(null)

    private val weights = combine(authRepository.user.map { it?.id }, month, ::Pair)
        .distinctUntilChanged()
        .flatMapLatest { (userId, month) ->
            val empty = WeightCalendarState(today.value, month)
            if (userId == null) return@flatMapLatest flowOf(empty)
            val days = calendarOf(month)
            repository.observeDays(userId, days.first(), days.last())
                .map { entries ->
                    empty.copy(isLoading = false, weights = entries?.associate { it.day to it.weightKg })
                }
                .onStart { emit(empty) }
        }

    val state: StateFlow<WeightCalendarState> =
        combine(weights, today, error) { state, today, error -> state.copy(today = today, error = error) }
            .stateIn(
                viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightCalendarState(today.value, month.value),
            )

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        today.value = LocalDate.now(clock)
    }

    fun moveMonth(by: Long) = month.update { minOf(it.plusMonths(by), YearMonth.now(clock)) }

    fun goToToday() {
        month.value = YearMonth.now(clock)
    }

    fun save(day: LocalDate, weightKg: Double, profile: Profile) {
        val entry = WeightEntry(day, weightKg)
        change { userId ->
            val recent = repository.observeRecent(userId).first().orEmpty()
            // A first weight for an old day says nothing about the weight in the profile now.
            val isCurrent = day == LocalDate.now(clock) || recent.isNotEmpty()
            repository.save(userId, entry, updatesProfile = isCurrent && profile.follows(entry, recent))
        }
    }

    fun remove(day: LocalDate) = change { repository.delete(it, day) }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch { if (!action(userId)) error.value = R.string.error_save }
    }
}
