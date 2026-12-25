package com.rohitlko.swasthly.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.AuthUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Knows who is logged in, so the app can show either the login screens or Home. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    val user: StateFlow<AuthUser?> = authRepository.user
        .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.currentUser)

    fun logOut() = authRepository.logOut()
}
