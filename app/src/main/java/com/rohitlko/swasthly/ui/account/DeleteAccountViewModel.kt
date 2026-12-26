package com.rohitlko.swasthly.ui.account

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.account.AccountDeletion
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import com.rohitlko.swasthly.data.auth.GoogleSignInResult
import com.rohitlko.swasthly.data.auth.LoginMethod
import com.rohitlko.swasthly.ui.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeleteAccountState(
    val methods: Set<LoginMethod>,
    val understands: Boolean = false,
    val password: String = "",
    val isBusy: Boolean = false,
    @StringRes val passwordError: Int? = null,
    @StringRes val error: Int? = null,
)

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignIn: GoogleSignIn,
    private val deletion: AccountDeletion,
) : ViewModel() {

    // Compose state rather than StateFlow: text fields can drop letters if updates arrive late.
    var state by mutableStateOf(DeleteAccountState(authRepository.loginMethods()))
        private set

    fun setUnderstands(understands: Boolean) {
        state = state.copy(understands = understands)
    }

    fun setPassword(password: String) {
        state = state.copy(password = password, passwordError = null, error = null)
    }

    fun deleteWithPassword() {
        if (state.password.isEmpty()) {
            state = state.copy(passwordError = R.string.error_password_empty)
            return
        }
        confirm {
            val error = authRepository.confirmPassword(state.password)
            if (error == AuthError.WrongCredentials) {
                state = state.copy(passwordError = R.string.delete_wrong_password)
                false
            } else {
                passed(error)
            }
        }
    }

    fun deleteWithGoogle(activityContext: Context) = confirm {
        when (val result = googleSignIn.pickAccount(activityContext)) {
            is GoogleSignInResult.Success -> passed(authRepository.confirmGoogle(result.idToken))
            is GoogleSignInResult.Failed -> passed(result.error)
            GoogleSignInResult.Cancelled -> false
        }
    }

    private fun passed(error: AuthError?): Boolean {
        state = state.copy(error = error?.message())
        return error == null
    }

    /** Nothing is deleted before the login was confirmed. */
    private fun confirm(isConfirmed: suspend () -> Boolean) {
        if (state.isBusy || !state.understands) return
        state = state.copy(isBusy = true, error = null, passwordError = null)
        viewModelScope.launch {
            if (isConfirmed()) {
                state = state.copy(password = "") // Don't keep it in memory.
                deletion.start()
            }
            state = state.copy(isBusy = false)
        }
    }
}
