package com.rohitlko.swasthly.data.auth

import kotlinx.coroutines.flow.StateFlow

data class AuthUser(val id: String, val email: String, val isEmailVerified: Boolean)

enum class AuthError {
    WrongCredentials,
    InvalidEmail,
    EmailInUse,
    WeakPassword,
    NoInternet,
    TooManyAttempts,
    NoGoogleAccount,
    Unknown,
}

/** Every function that returns [AuthError] returns null on success. */
interface AuthRepository {
    /** The logged-in user, or null when logged out. */
    val user: StateFlow<AuthUser?>

    suspend fun logIn(email: String, password: String): AuthError?

    /** Logs in with Google, creating the account the first time. */
    suspend fun logInWithGoogle(idToken: String): AuthError?

    /** Creates the account, logs in and sends the verification email. */
    suspend fun signUp(email: String, password: String): AuthError?

    /** Also succeeds when no account exists, so nobody can find out who is registered. */
    suspend fun sendPasswordReset(email: String): AuthError?

    suspend fun sendVerificationEmail(): AuthError?

    /** Asks the server whether the email has been verified, then updates [user]. */
    suspend fun refreshUser(): AuthError?

    fun logOut()
}
