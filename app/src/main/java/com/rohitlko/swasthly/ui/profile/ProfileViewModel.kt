package com.rohitlko.swasthly.ui.profile

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.settings.Appearance
import com.rohitlko.swasthly.data.settings.AppearanceSettings
import com.rohitlko.swasthly.data.steps.StepsAvailability
import com.rohitlko.swasthly.data.steps.StepsSource
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.WeightEnds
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class ProfileState(
    val today: LocalDate,
    /** Null without a weigh-in. */
    val weights: WeightEnds? = null,
    val appearance: Appearance = Appearance.System,
    /** False on a phone that can't have Health Connect. */
    val hasSteps: Boolean = false,
    @StringRes val error: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    weightRepository: WeightRepository,
    private val profileRepository: ProfileRepository,
    private val appearanceSettings: AppearanceSettings,
    stepsSource: StepsSource,
    private val clock: Clock,
) : ViewModel() {

    private val error = MutableStateFlow<Int?>(null)
    private val hasSteps = stepsSource.availability != StepsAvailability.Impossible

    val state: StateFlow<ProfileState> = combine(
        authRepository.user.map { it?.id }.distinctUntilChanged()
            .flatMapLatest { if (it == null) flowOf(null) else weightRepository.observeEnds(it) },
        appearanceSettings.appearance,
        error,
    ) { weights, appearance, error -> ProfileState(LocalDate.now(clock), weights, appearance, hasSteps, error) }
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            ProfileState(LocalDate.now(clock), appearance = appearanceSettings.appearance.value, hasSteps = hasSteps),
        )

    fun setAppearance(appearance: Appearance) = appearanceSettings.set(appearance)

    /** Only how numbers are shown: everything is saved in kg and cm. */
    fun setUnits(profile: Profile, units: Units) {
        if (units == profile.units) return
        error.value = null
        viewModelScope.launch {
            val userId = authRepository.user.first()?.id ?: return@launch
            if (!profileRepository.save(userId, profile.copy(units = units))) error.value = R.string.profile_error_save
        }
    }
}
