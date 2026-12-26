package com.rohitlko.swasthly.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.account.AccountData
import com.rohitlko.swasthly.data.account.AccountDeletion
import com.rohitlko.swasthly.data.account.Consent
import com.rohitlko.swasthly.data.account.DeletionState
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.settings.CrashReports
import com.rohitlko.swasthly.reminders.Reminders
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SessionState {
    data object LoggedOut : SessionState
    data class VerifyEmail(val user: AuthUser) : SessionState
    data object LoadingProfile : SessionState
    data class NeedsConsent(val user: AuthUser, val hasFailed: Boolean) : SessionState
    data object DeletingAccount : SessionState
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
    private val accountData: AccountData,
    private val accountDeletion: AccountDeletion,
    private val crashReports: CrashReports,
) : ViewModel() {

    private val retries = MutableStateFlow(0)
    private val hasConsentFailed = MutableStateFlow(false)

    /** Failed or done until the user has read it. */
    val deletion: StateFlow<DeletionState> = accountDeletion.state

    val state: StateFlow<SessionState> =
        combine(authRepository.user, retries, accountDeletion.state) { user, retry, deletion ->
            Triple(user, retry, deletion == DeletionState.Running)
        }
            .distinctUntilChanged()
            .flatMapLatest { (user, _, isDeleting) ->
                if (isDeleting) flowOf(SessionState.DeletingAccount) else stateFor(user)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    fun logOut() {
        reminders.turnOff()
        crashReports.turn(on = false) // The next person on this phone decides for themselves.
        authRepository.logOut()
        viewModelScope.launch { googleSignIn.forgetAccount() }
    }

    fun agree(sendsCrashReports: Boolean) {
        val userId = authRepository.user.value?.id ?: return
        hasConsentFailed.value = false
        crashReports.turn(sendsCrashReports)
        viewModelScope.launch { hasConsentFailed.value = !accountData.giveConsent(userId) }
    }

    fun dismissDeletion() = accountDeletion.dismiss()

    fun retry() {
        viewModelScope.launch {
            authRepository.refreshUser()
            retries.value++
        }
    }

    private fun stateFor(user: AuthUser?): Flow<SessionState> = when {
        user == null -> flowOf(SessionState.LoggedOut)
        !user.isEmailVerified -> flowOf(SessionState.VerifyEmail(user))
        else -> combine(
            profileRepository.observe(user.id),
            accountData.observeConsent(user.id),
            hasConsentFailed,
        ) { status, consent, hasFailed ->
            when (status) {
                ProfileStatus.Offline -> SessionState.ProfileUnavailable(isOffline = true)
                ProfileStatus.Failed -> SessionState.ProfileUnavailable(isOffline = false)
                // Someone who used the app before isn't locked out just because loading failed.
                is ProfileStatus.Found ->
                    if (consent == Consent.Missing) SessionState.NeedsConsent(user, hasFailed)
                    else SessionState.Ready(user, status.profile)
                ProfileStatus.Missing -> when (consent) {
                    Consent.Given -> SessionState.NeedsProfile(user)
                    Consent.Missing -> SessionState.NeedsConsent(user, hasFailed)
                    Consent.Unknown -> SessionState.ProfileUnavailable(isOffline = false)
                }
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
