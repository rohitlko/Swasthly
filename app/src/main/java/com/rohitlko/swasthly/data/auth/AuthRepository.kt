package com.rohitlko.swasthly.data.auth

import kotlinx.coroutines.flow.Flow

data class AuthUser(val id: String, val email: String)

enum class AuthError {
    WrongCredentials,
    InvalidEmail,
    EmailInUse,
    WeakPassword,
    NoInternet,
    TooManyAttempts,
    Unknown,
}

interface AuthRepository {
    /** The logged-in user right now, or null. */
    val currentUser: AuthUser?

    /** Emits the logged-in user, or null, every time it changes. */
    val user: Flow<AuthUser?>

    /** Returns null on success. */
    suspend fun logIn(email: String, password: String): AuthError?

    /** Creates the account and logs in. Returns null on success. */
    suspend fun signUp(email: String, password: String): AuthError?

    fun logOut()
}
