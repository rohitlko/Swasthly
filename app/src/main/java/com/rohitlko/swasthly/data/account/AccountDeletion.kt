package com.rohitlko.swasthly.data.account

import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import com.rohitlko.swasthly.data.settings.CrashReports
import com.rohitlko.swasthly.data.steps.StepsStore
import com.rohitlko.swasthly.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

/** Lives as long as the app. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

enum class DeletionState { Idle, Running, Failed, Done }

/** Deletes the account. Doesn't stop when a screen closes. */
@Singleton
class AccountDeletion @Inject constructor(
    private val authRepository: AuthRepository,
    private val accountData: AccountData,
    private val reminders: Reminders,
    private val googleSignIn: GoogleSignIn,
    private val crashReports: CrashReports,
    private val stepsStore: StepsStore,
    @AppScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(DeletionState.Idle)
    val state: StateFlow<DeletionState> = _state.asStateFlow()

    /** The user must have confirmed their password or Google account just before. */
    fun start() {
        val user = authRepository.user.value ?: return
        if (_state.value == DeletionState.Running) return
        _state.value = DeletionState.Running
        scope.launch { _state.value = if (delete(user)) DeletionState.Done else DeletionState.Failed }
    }

    /** The user has read the result. */
    fun dismiss() {
        if (_state.value != DeletionState.Running) _state.value = DeletionState.Idle
    }

    /** The login goes last: without it, nobody could delete what's left. */
    private suspend fun delete(user: AuthUser): Boolean {
        // The email may have been verified on another phone, and then there can be data.
        if (authRepository.refreshUser() != null) return false
        val isVerified = authRepository.user.value?.isEmailVerified ?: return false
        // Without a verified email, nothing could be saved, and the rules refuse to look.
        if (isVerified && !accountData.deleteAll(user.id)) return false
        if (authRepository.deleteUser() != null) return false
        reminders.turnOff()
        crashReports.turn(on = false)
        stepsStore.clear()
        googleSignIn.forgetAccount()
        return true
    }
}
