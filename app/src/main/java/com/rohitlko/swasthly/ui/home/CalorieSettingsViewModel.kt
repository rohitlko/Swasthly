package com.rohitlko.swasthly.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.settings.CalorieSettingsRepository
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
import javax.inject.Inject

data class CalorieSettingsState(
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val addsBurnt: Boolean? = null,
    @StringRes val error: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalorieSettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repository: CalorieSettingsRepository,
) : ViewModel() {

    private val error = MutableStateFlow<Int?>(null)

    val state: StateFlow<CalorieSettingsState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(CalorieSettingsState())
                combine(repository.observeAddsBurnt(userId), error) { addsBurnt, error ->
                    CalorieSettingsState(isLoading = false, addsBurnt, error)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalorieSettingsState())

    fun setAddsBurnt(addsBurnt: Boolean) {
        val userId = authRepository.user.value?.id ?: return
        error.value = null
        viewModelScope.launch {
            if (!repository.setAddsBurnt(userId, addsBurnt)) error.value = R.string.error_save
        }
    }
}
