package com.rohitlko.swasthly.ui.auth

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ResetPasswordState(
    val email: String = "",
    @StringRes val emailError: Int? = null,
    @StringRes val formError: Int? = null,
    val isLoading: Boolean = false,
    val isSent: Boolean = false,
)

@HiltViewModel
class ResetPasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    var state by mutableStateOf(ResetPasswordState())
        private set

    fun onEmailChange(value: String) {
        state = state.copy(email = value, emailError = null, formError = null)
    }

    fun sendLink() {
        if (state.isLoading) return
        val email = state.email.trim()
        val invalid = emailError(email)
        state = state.copy(
            email = email,
            emailError = invalid,
            formError = null,
            isLoading = invalid == null,
        )
        if (invalid != null) return

        viewModelScope.launch {
            val error = authRepository.sendPasswordReset(email)
            state = state.copy(formError = error?.message(), isLoading = false, isSent = error == null)
        }
    }
}
