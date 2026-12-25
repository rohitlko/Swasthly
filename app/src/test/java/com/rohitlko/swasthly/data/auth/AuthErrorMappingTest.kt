package com.rohitlko.swasthly.data.auth

import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthErrorMappingTest {

    private fun check(expected: AuthError, exception: FirebaseException) =
        assertEquals(expected, exception.toAuthError())

    @Test
    fun `wrong password and unknown account look the same`() {
        check(
            AuthError.WrongCredentials,
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "x"),
        )
        check(
            AuthError.WrongCredentials,
            FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "x"),
        )
    }

    @Test
    fun `badly written email`() = check(
        AuthError.InvalidEmail,
        FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", "x"),
    )

    @Test
    fun `weak password is not mistaken for wrong credentials`() = check(
        AuthError.WeakPassword,
        FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", "x", "too weak"),
    )

    @Test
    fun `email already registered`() = check(
        AuthError.EmailInUse,
        FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "x"),
    )

    @Test
    fun `no internet`() = check(AuthError.NoInternet, FirebaseNetworkException("x"))

    @Test
    fun `too many attempts`() =
        check(AuthError.TooManyAttempts, FirebaseTooManyRequestsException("x"))

    @Test
    fun `anything else`() = check(AuthError.Unknown, FirebaseException("x"))
}
