package com.rohitlko.swasthly.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.reminders.Reminders
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SessionState {
    data object LoggedOut : SessionState
    data class VerifyEmail(val user: AuthUser) : SessionState
    data object LoadingProfile : SessionState
    data class ProfileUnavailable(val isOffline: Boolean) : SessionState
    data class NeedsProfile(val user: AuthUser) : SessionState
    data class Ready(val user: AuthUser, val profile: Profile) : SessionState
}

/** Decides which part of the app to show: login, verify email, profile setup or Home. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignIn: GoogleSignIn,
    private val profileRepository: ProfileRepository,
    private val reminders: Reminders,
) : ViewModel() {

    private val retries = MutableStateFlow(0)

    val state: StateFlow<SessionState> =
        combine(authRepository.user, retries) { user, _ -> user }
            .flatMapLatest { user -> stateFor(user) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    fun logOut() {
        reminders.turnOff()
        authRepository.logOut()
        viewModelScope.launch { googleSignIn.forgetAccount() }
    }

    fun retry() {
        viewModelScope.launch {
            authRepository.refreshUser()
            retries.value++
        }
    }

    private fun stateFor(user: AuthUser?): Flow<SessionState> = when {
        user == null -> flowOf(SessionState.LoggedOut)
        !user.isEmailVerified -> flowOf(SessionState.VerifyEmail(user))
        else -> profileRepository.observe(user.id)
            .map { status ->
                when (status) {
                    is ProfileStatus.Found -> SessionState.Ready(user, status.profile)
                    ProfileStatus.Missing -> SessionState.NeedsProfile(user)
                    ProfileStatus.Offline -> SessionState.ProfileUnavailable(isOffline = true)
                    ProfileStatus.Failed -> SessionState.ProfileUnavailable(isOffline = false)
                }
            }
            .onStart { emit(SessionState.LoadingProfile) }
    }

    /** Known immediately, so the login screen never flashes for someone who is logged in. */
    private fun initialState(): SessionState {
        val user = authRepository.user.value
        return when {
            user == null -> SessionState.LoggedOut
            !user.isEmailVerified -> SessionState.VerifyEmail(user)
            else -> SessionState.LoadingProfile
        }
    }
}
