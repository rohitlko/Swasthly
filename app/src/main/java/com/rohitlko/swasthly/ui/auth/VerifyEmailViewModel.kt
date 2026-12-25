package com.rohitlko.swasthly.ui.auth

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

const val RESEND_WAIT_SECONDS = 60

data class VerifyEmailState(
    val isChecking: Boolean = false,
    val isSending: Boolean = false,
    val resendInSeconds: Int = 0,
    @StringRes val info: Int? = null,
    @StringRes val error: Int? = null,
)

/** When the email turns out to be verified, the session changes and the app opens Home by itself. */
@HiltViewModel
class VerifyEmailViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    var state by mutableStateOf(VerifyEmailState())
        private set

    init {
        startResendWait()
    }

    /** Runs whenever the user returns to the app. Stays quiet if there is nothing new. */
    fun checkQuietly() = check(showResult = false)

    fun checkNow() = check(showResult = true)

    fun resend() {
        if (state.isSending || state.resendInSeconds > 0) return
        state = state.copy(isSending = true, info = null, error = null)
        viewModelScope.launch {
            val error = authRepository.sendVerificationEmail()
            state = state.copy(
                isSending = false,
                info = R.string.verify_resent.takeIf { error == null },
                error = error?.message(),
            )
            if (error == null) startResendWait()
        }
    }

    private fun check(showResult: Boolean) {
        if (state.isChecking) return
        state = state.copy(isChecking = true)
        if (showResult) state = state.copy(info = null, error = null)
        viewModelScope.launch {
            val error = authRepository.refreshUser()
            state = state.copy(isChecking = false)
            if (showResult && authRepository.user.value?.isEmailVerified == false) {
                state = state.copy(error = error?.message() ?: R.string.verify_not_yet)
            }
        }
    }

    private fun startResendWait() {
        state = state.copy(resendInSeconds = RESEND_WAIT_SECONDS)
        viewModelScope.launch {
            while (state.resendInSeconds > 0) {
                delay(1_000)
                state = state.copy(resendInSeconds = state.resendInSeconds - 1)
            }
        }
    }
}
