package com.rohitlko.swasthly.data.auth

import kotlinx.coroutines.flow.MutableStateFlow

/** Stands in for Firebase in tests, so they run without internet. */
class FakeAuthRepository(initialUser: AuthUser? = null) : AuthRepository {
    val calls = mutableListOf<String>()
    var nextError: AuthError? = null

    /** Set to true to act as if the user opened the link in the email. */
    var linkOpened = false

    override val user = MutableStateFlow(initialUser)

    override suspend fun logIn(email: String, password: String): AuthError? {
        calls += "logIn $email $password"
        return finishLogin(email)
    }

    override suspend fun logInWithGoogle(idToken: String): AuthError? {
        calls += "logInWithGoogle $idToken"
        return nextError
    }

    override suspend fun signUp(email: String, password: String): AuthError? {
        calls += "signUp $email $password"
        return finishLogin(email)
    }

    override suspend fun sendPasswordReset(email: String): AuthError? {
        calls += "sendPasswordReset $email"
        return nextError
    }

    override suspend fun sendVerificationEmail(): AuthError? {
        calls += "sendVerificationEmail"
        return nextError
    }

    override suspend fun refreshUser(): AuthError? {
        calls += "refreshUser"
        if (nextError == null) user.value = user.value?.copy(isEmailVerified = linkOpened)
        return nextError
    }

    var methods = setOf(LoginMethod.Password)

    override fun loginMethods() = methods

    override suspend fun confirmPassword(password: String): AuthError? {
        calls += "confirmPassword $password"
        return nextError
    }

    override suspend fun confirmGoogle(idToken: String): AuthError? {
        calls += "confirmGoogle $idToken"
        return nextError
    }

    override suspend fun deleteUser(): AuthError? {
        calls += "deleteUser"
        if (nextError == null) user.value = null
        return nextError
    }

    override fun logOut() {
        user.value = null
    }

    private fun finishLogin(email: String): AuthError? {
        if (nextError == null) {
            user.value = AuthUser(id = "test-id", email = email, isEmailVerified = false)
        }
        return nextError
    }
}
