package com.rohitlko.swasthly.data.auth

import kotlinx.coroutines.flow.MutableStateFlow

/** Stands in for Firebase in tests, so they run without internet. */
class FakeAuthRepository(initialUser: AuthUser? = null) : AuthRepository {
    val calls = mutableListOf<String>()
    var nextError: AuthError? = null

    override val user = MutableStateFlow(initialUser)
    override val currentUser: AuthUser? get() = user.value

    override suspend fun logIn(email: String, password: String): AuthError? {
        calls += "logIn $email $password"
        return finish(email)
    }

    override suspend fun signUp(email: String, password: String): AuthError? {
        calls += "signUp $email $password"
        return finish(email)
    }

    override fun logOut() {
        user.value = null
    }

    private fun finish(email: String): AuthError? {
        if (nextError == null) user.value = AuthUser(id = "test-id", email = email)
        return nextError
    }
}
