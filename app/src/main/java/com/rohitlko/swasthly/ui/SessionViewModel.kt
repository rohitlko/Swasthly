package com.rohitlko.swasthly.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Knows who is logged in, so the app can pick the login, verify-email or Home screen. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignIn: GoogleSignIn,
) : ViewModel() {

    val user: StateFlow<AuthUser?> = authRepository.user

    fun logOut() {
        authRepository.logOut()
        viewModelScope.launch { googleSignIn.forgetAccount() }
    }
}
