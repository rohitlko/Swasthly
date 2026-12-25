package com.rohitlko.swasthly.ui.auth

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import com.rohitlko.swasthly.data.auth.GoogleSignInResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

const val MIN_PASSWORD_LENGTH = 8

data class AuthFormState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    @StringRes val confirmPasswordError: Int? = null,
    @StringRes val formError: Int? = null,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
) {
    val isBusy: Boolean get() = isLoading || isGoogleLoading
}

/** Holds the form for the login and sign-up screens. Each screen gets its own copy. */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignIn: GoogleSignIn,
) : ViewModel() {

    // Compose state rather than StateFlow: text fields can drop letters if updates arrive late.
    var state by mutableStateOf(AuthFormState())
        private set

    fun onEmailChange(value: String) {
        state = state.copy(email = value, emailError = null, formError = null)
    }

    fun onPasswordChange(value: String) {
        state = state.copy(
            password = value,
            passwordError = null,
            confirmPasswordError = null,
            formError = null,
        )
    }

    fun onConfirmPasswordChange(value: String) {
        state = state.copy(confirmPassword = value, confirmPasswordError = null, formError = null)
    }

    fun logIn() {
        val form = state
        submit(
            form.copy(
                emailError = emailError(form.email),
                passwordError = R.string.error_password_empty.takeIf { form.password.isEmpty() },
            ),
            authRepository::logIn,
        )
    }

    fun signUp() {
        val form = state
        submit(
            form.copy(
                emailError = emailError(form.email),
                passwordError = R.string.error_password_short
                    .takeIf { form.password.length < MIN_PASSWORD_LENGTH },
                confirmPasswordError = R.string.error_password_mismatch
                    .takeIf { form.password != form.confirmPassword },
            ),
            authRepository::signUp,
        )
    }

    fun continueWithGoogle(activityContext: Context) {
        if (state.isBusy) return
        state = state.copy(
            emailError = null,
            passwordError = null,
            confirmPasswordError = null,
            formError = null,
            isGoogleLoading = true,
        )
        viewModelScope.launch {
            val error = when (val result = googleSignIn.pickAccount(activityContext)) {
                is GoogleSignInResult.Success -> authRepository.logInWithGoogle(result.idToken)
                is GoogleSignInResult.Failed -> result.error
                GoogleSignInResult.Cancelled -> null
            }
            state = state.copy(formError = error?.message(), isGoogleLoading = false)
        }
    }

    private fun submit(checked: AuthFormState, request: suspend (String, String) -> AuthError?) {
        if (checked.isBusy) return

        val isValid = checked.emailError == null &&
            checked.passwordError == null &&
            checked.confirmPasswordError == null
        state = checked.copy(formError = null, isLoading = isValid)
        if (!isValid) return

        viewModelScope.launch {
            val error = request(checked.email.trim(), checked.password)
            state = if (error == null) {
                AuthFormState() // Don't keep the password in memory once logged in.
            } else {
                checked.copy(formError = error.message(), isLoading = false)
            }
        }
    }
}
