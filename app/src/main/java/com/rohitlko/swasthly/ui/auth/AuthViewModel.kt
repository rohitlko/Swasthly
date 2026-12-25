package com.rohitlko.swasthly.ui.auth

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

const val MIN_PASSWORD_LENGTH = 8

private val EMAIL_PATTERN = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")

data class AuthFormState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    @StringRes val confirmPasswordError: Int? = null,
    @StringRes val formError: Int? = null,
    val isLoading: Boolean = false,
)

/** Holds the form for the login and sign-up screens. Each screen gets its own copy. */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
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

    private fun submit(checked: AuthFormState, request: suspend (String, String) -> AuthError?) {
        if (checked.isLoading) return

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

    @StringRes
    private fun emailError(email: String): Int? =
        R.string.error_email_invalid.takeUnless { EMAIL_PATTERN.matches(email.trim()) }
}

@StringRes
private fun AuthError.message(): Int = when (this) {
    AuthError.WrongCredentials -> R.string.error_wrong_credentials
    AuthError.InvalidEmail -> R.string.error_email_invalid
    AuthError.EmailInUse -> R.string.error_email_in_use
    AuthError.WeakPassword -> R.string.error_weak_password
    AuthError.NoInternet -> R.string.error_no_internet
    AuthError.TooManyAttempts -> R.string.error_too_many_attempts
    AuthError.Unknown -> R.string.error_unknown
}
