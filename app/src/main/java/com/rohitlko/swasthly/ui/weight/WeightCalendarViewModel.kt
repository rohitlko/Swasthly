package com.rohitlko.swasthly.ui.weight

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.follows
import com.rohitlko.swasthly.domain.withTrendDays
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

/** The weigh-ins up to today, for the chart. */
data class WeightHistory(
    val range: ProgressRange = ProgressRange.Month,
    /** The first day that was asked for. Null while nothing is loaded yet. */
    val from: LocalDate? = null,
    /** Oldest first. Null while loading, or if loading failed. */
    val entries: List<WeightEntry>? = null,
)

data class WeightCalendarState(
    val today: LocalDate,
    val month: YearMonth,
    val isLoading: Boolean = true,
    /** In kg. Null while loading, or if loading failed. */
    val weights: Map<LocalDate, Double>? = null,
    @StringRes val error: Int? = null,
    /** The newest weigh-ins, for the card at the top. */
    val newest: WeightState = WeightState(today),
    /** Where the way to the target starts. */
    val first: WeightEntry? = null,
    /** What was chosen for the chart. [history] follows once its days are loaded. */
    val range: ProgressRange = ProgressRange.Month,
    val history: WeightHistory = WeightHistory(),
) {
    /** Everything that is loaded, whichever part of the page asked for it. */
    val known: Map<LocalDate, Double>
        get() = (newest.entries.orEmpty() + history.entries.orEmpty()).associate { it.day to it.weightKg } + weights.orEmpty()
}

/** The days in the chart, ending today. */
fun chartDates(range: ProgressRange, today: LocalDate): Dates =
    Dates(today.minusDays(if (range == ProgressRange.ThreeMonths) 89 else 29), today)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeightCalendarViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repository: WeightRepository,
    private val clock: Clock,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val range = MutableStateFlow(ProgressRange.Month)
    private val error = MutableStateFlow<Int?>(null)
    private val userId = authRepository.user.map { it?.id }.distinctUntilChanged()

    /** Also covers this month's calendar, so its days aren't read twice. */
    private fun historyStart(range: ProgressRange, today: LocalDate): LocalDate =
        minOf(chartDates(range, today).withTrendDays().from, calendarOf(YearMonth.from(today)).first())

    // While another range loads, the old one stays, so the chart can glide.
    private val history: StateFlow<WeightHistory> = combine(userId, range, today, ::Triple)
        .flatMapLatest { (userId, range, today) ->
            if (userId == null) return@flatMapLatest flowOf(WeightHistory(range))
            val from = historyStart(range, today)
            repository.observeDays(userId, from, today).map { WeightHistory(range, from, it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightHistory())

    /** A month the chart already has is taken from there. Other months are loaded on their own. */
    private data class MonthPlan(val userId: String?, val month: YearMonth, val isInHistory: Boolean)

    private val weights = combine(userId, month, range, today) { userId, month, range, today ->
        MonthPlan(userId, month, isInHistory = calendarOf(month).first() >= historyStart(range, today))
    }
        .distinctUntilChanged()
        .flatMapLatest { (userId, month, isInHistory) ->
            val empty = WeightCalendarState(today.value, month)
            if (userId == null) return@flatMapLatest flowOf(empty)
            val days = calendarOf(month)
            fun List<WeightEntry>?.asState() =
                empty.copy(isLoading = false, weights = this?.associate { it.day to it.weightKg })
            if (isInHistory) {
                history.map { history ->
                    if (history.from == null || history.from > days.first()) empty
                    else history.entries?.filter { it.day in days.first()..days.last() }.asState()
                }
            } else {
                repository.observeDays(userId, days.first(), days.last()).map { it.asState() }.onStart { emit(empty) }
            }
        }

    private val newest = userId.flatMapLatest { userId ->
        if (userId == null) flowOf(WeightState(today.value) to null)
        else combine(repository.observeRecent(userId), repository.observeEnds(userId)) { recent, ends ->
            WeightState(today.value, isLoading = false, recent) to ends?.first
        }.onStart { emit(WeightState(today.value) to null) }
    }

    val state: StateFlow<WeightCalendarState> =
        combine(
            weights, newest, history, combine(today, range, ::Pair), error,
        ) { state, (newest, first), history, (today, range), error ->
            state.copy(today = today, error = error, range = range, newest = newest.copy(today = today), first = first, history = history)
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightCalendarState(today.value, month.value),
        )

    fun setRange(range: ProgressRange) {
        this.range.value = range
    }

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
