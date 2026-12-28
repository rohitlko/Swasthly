package com.rohitlko.swasthly.ui.steps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.steps.StepsAvailability
import com.rohitlko.swasthly.data.steps.StepsSettings
import com.rohitlko.swasthly.data.steps.StepsSource
import com.rohitlko.swasthly.data.steps.StepsStore
import com.rohitlko.swasthly.domain.STEP_GOALS
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.USUAL_STEP_GOAL
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.firstStepsDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

enum class StepsAccess { Impossible, NeedsInstall, NeedsPermission, Connected }

data class StepsState(
    val shown: ShownDay,
    val access: StepsAccess = StepsAccess.Impossible,
    /** Home leaves steps out. The page can still be opened from the profile. */
    val isHidden: Boolean = false,
    val goal: Int = USUAL_STEP_GOAL,
    /** Only days with steps: for the others nobody knows whether there were none or nothing counted. */
    val days: Map<LocalDate, Int> = emptyMap(),
    val isLoading: Boolean = true,
    val hasFailed: Boolean = false,
    /** Health Connect doesn't share anything older. */
    val firstDay: LocalDate? = null,
    /** The user said no. After the second time, Android doesn't ask any more. */
    val wasRefused: Boolean = false,
    /** Connected before, but access was taken back in Health Connect. */
    val wasTakenBack: Boolean = false,
    val phoneCounts: Boolean = false,
    /** Goes up when today's goal was reached and there wasn't any confetti yet. */
    val goalsReached: Int = 0,
) {
    val steps: Int? get() = days[shown.day]
    val stepsToday: Int? get() = days[shown.today]
    val isOnHome: Boolean get() = access != StepsAccess.Impossible && !isHidden
}

/** For the card on Home and for the page, which each have their own. What they share is in the [store]. */
@HiltViewModel
class StepsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val source: StepsSource,
    private val store: StepsStore,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(StepsState(ShownDay(LocalDate.now(clock))).with(settings()))
    val state: StateFlow<StepsState> = _state.asStateFlow()

    private var reading: Job? = null

    /** Call when the app is opened again, and now and then while it's open. */
    fun refresh() {
        // Something may have changed on the other page, in Health Connect or in the Play Store.
        _state.update { it.copy(shown = it.shown.copy(today = LocalDate.now(clock))).with(settings()) }
        // Said no at first, and may have turned it on in Health Connect since.
        if (state.value.wasRefused) viewModelScope.launch { if (source.isAllowed() == true) onAnswer(isAllowed = true) }
        else read()
    }

    fun choose(day: LocalDate) {
        _state.update { it.copy(shown = it.shown.choose(day)) }
        read()
    }

    fun moveMonth(by: Long) {
        _state.update { it.copy(shown = it.shown.moveMonth(by)) }
        read()
    }

    /** [ask] opens Health Connect's question. It isn't needed if the user already said yes there. */
    fun connect(ask: () -> Unit) {
        viewModelScope.launch { if (source.isAllowed() == true) onAnswer(isAllowed = true) else ask() }
    }

    fun onAnswer(isAllowed: Boolean) {
        _state.update { it.copy(wasRefused = !isAllowed, wasTakenBack = it.wasTakenBack && !isAllowed) }
        if (isAllowed) change { it.copy(connectedOn = it.connectedOn ?: LocalDate.now(clock), isHidden = false) }
        refresh()
    }

    /** From "Not now" on Home, or to stop reading steps. The goal stays, in case the user comes back. */
    fun hide() {
        change { it.copy(connectedOn = null, isHidden = true) }
        _state.update { it.copy(wasRefused = false, days = emptyMap(), isLoading = true) }
        refresh()
    }

    fun setGoal(goal: Int) {
        if (goal !in STEP_GOALS) return
        val today = LocalDate.now(clock)
        // Reaching a goal by making it smaller isn't something to celebrate.
        val isReached = (state.value.stepsToday ?: 0) >= goal
        change { it.copy(goal = goal, celebratedOn = if (isReached) today else it.celebratedOn) }
    }

    /** Call when the page shows today's steps. */
    fun celebrate() {
        val now = state.value
        val today = now.shown.today
        if ((now.stepsToday ?: 0) < now.goal || settings().celebratedOn == today) return
        change { it.copy(celebratedOn = today) }
        _state.update { it.copy(goalsReached = it.goalsReached + 1) }
    }

    /** Everything the page shows: the chosen day with the six before it, and the month in the calendar. */
    private fun read() {
        reading?.cancel()
        val connectedOn = settings().connectedOn ?: return
        if (source.availability != StepsAvailability.Installed) return
        reading = viewModelScope.launch {
            when (source.isAllowed()) {
                null -> return@launch fail()
                // Taken back in Health Connect.
                false -> return@launch _state.update {
                    it.copy(access = StepsAccess.NeedsPermission, wasTakenBack = true, days = emptyMap())
                }
                true -> Unit
            }
            val shown = state.value.shown
            val calendar = calendarOf(shown.month)
            val oldest = firstStepsDay(connectedOn)
            val first = maxOf(minOf(calendar.first(), shown.day.minusDays(6)), oldest)
            // Today is always read, for the confetti.
            val last = shown.today
            val days = source.read(minOf(first, last), last) ?: return@launch fail()
            _state.update {
                it.copy(
                    access = StepsAccess.Connected, wasTakenBack = false,
                    days = days, isLoading = false, hasFailed = false, firstDay = oldest,
                )
            }
        }
    }

    /** What was read before stays on screen. */
    private fun fail() = _state.update { it.copy(isLoading = false, hasFailed = true) }

    private fun settings(): StepsSettings = authRepository.user.value?.let { store.load(it.id) } ?: StepsSettings()

    private fun change(change: (StepsSettings) -> StepsSettings) {
        val userId = authRepository.user.value?.id ?: return
        val settings = change(store.load(userId))
        store.save(userId, settings)
        _state.update { it.with(settings) }
    }

    private fun StepsState.with(settings: StepsSettings) = copy(
        access = when (source.availability) {
            StepsAvailability.Impossible -> StepsAccess.Impossible
            StepsAvailability.CanBeInstalled -> StepsAccess.NeedsInstall
            // Whether Health Connect still agrees is found out when reading.
            StepsAvailability.Installed ->
                if (settings.connectedOn == null || wasTakenBack) StepsAccess.NeedsPermission else StepsAccess.Connected
        },
        isHidden = settings.isHidden,
        goal = settings.goal,
        phoneCounts = source.phoneCounts,
    )
}
