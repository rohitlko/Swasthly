package com.rohitlko.swasthly.ui.weight

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.follows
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
import java.time.LocalDate
import javax.inject.Inject

data class WeightState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** Newest first. Null while loading, or if loading failed. */
    val entries: List<WeightEntry>? = null,
    @StringRes val error: Int? = null,
) {
    val latest: WeightEntry? get() = entries?.firstOrNull()
    val isDoneToday: Boolean get() = latest?.day == today
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeightViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repository: WeightRepository,
    private val clock: Clock,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<WeightState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(WeightState(today.value))
                combine(repository.observeRecent(userId), today, error) { entries, today, error ->
                    WeightState(today, isLoading = false, entries, error)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightState(today.value))

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        today.value = LocalDate.now(clock)
    }

    /** Saves today's weight. The profile follows it, so the calorie target stays right. */
    fun save(weightKg: Double, profile: Profile) {
        val userId = authRepository.user.value?.id ?: return
        val entry = WeightEntry(LocalDate.now(clock), weightKg)
        change { repository.save(userId, entry, profile.follows(entry, state.value.entries.orEmpty())) }
    }

    fun removeToday() {
        val userId = authRepository.user.value?.id ?: return
        change { repository.delete(userId, LocalDate.now(clock)) }
    }

    private fun change(action: suspend () -> Boolean) {
        error.value = null
        viewModelScope.launch { if (!action()) error.value = R.string.error_save }
    }
}
