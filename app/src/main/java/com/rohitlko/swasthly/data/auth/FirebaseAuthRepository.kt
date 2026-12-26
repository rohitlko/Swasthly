package com.rohitlko.swasthly.data.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : AuthRepository {

    private val _user = MutableStateFlow(firebaseAuth.currentUser?.toAuthUser())
    override val user: StateFlow<AuthUser?> = _user.asStateFlow()

    init {
        // Lives as long as the app, so the listener never needs removing.
        firebaseAuth.addAuthStateListener { publishUser() }
    }

    override suspend fun logIn(email: String, password: String): AuthError? =
        errorOrNull { firebaseAuth.signInWithEmailAndPassword(email, password) }

    override suspend fun logInWithGoogle(idToken: String): AuthError? {
        val error = errorOrNull {
            firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
        }
        // No password was typed, so "wrong email or password" would make no sense here.
        return if (error == AuthError.WrongCredentials) AuthError.Unknown else error
    }

    override suspend fun signUp(email: String, password: String): AuthError? =
        errorOrNull {
            firebaseAuth.createUserWithEmailAndPassword(email, password)
                // Attached to the request itself, so it still runs if the sign-up screen closes.
                // If sending fails, the user can tap "Resend email".
                .addOnSuccessListener { it.user?.sendEmailVerification() }
        }

    override suspend fun sendPasswordReset(email: String): AuthError? =
        errorOrNull { firebaseAuth.sendPasswordResetEmail(email) }
            .takeUnless { it == AuthError.WrongCredentials } // "No such account": keep it private.

    override suspend fun sendVerificationEmail(): AuthError? {
        val current = firebaseAuth.currentUser ?: return AuthError.Unknown
        return errorOrNull { current.sendEmailVerification() }
    }

    override suspend fun refreshUser(): AuthError? {
        val current = firebaseAuth.currentUser ?: return AuthError.Unknown
        var error = errorOrNull { current.reload() }
        if (error == null && current.isEmailVerified) {
            // The database checks the login token, and the old token still says "not verified".
            error = errorOrNull { current.getIdToken(true) }
        }
        publishUser()
        return error
    }

    override fun logOut() = firebaseAuth.signOut()

    override fun loginMethods(): Set<LoginMethod> =
        firebaseAuth.currentUser?.providerData.orEmpty().mapNotNull {
            when (it.providerId) {
                EmailAuthProvider.PROVIDER_ID -> LoginMethod.Password
                GoogleAuthProvider.PROVIDER_ID -> LoginMethod.Google
                else -> null
            }
        }.toSet()

    override suspend fun confirmPassword(password: String): AuthError? {
        val current = firebaseAuth.currentUser ?: return AuthError.Unknown
        val credential = EmailAuthProvider.getCredential(current.email.orEmpty(), password)
        return errorOrNull { current.reauthenticate(credential) }
    }

    override suspend fun confirmGoogle(idToken: String): AuthError? {
        val current = firebaseAuth.currentUser ?: return AuthError.Unknown
        val error = errorOrNull { current.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)) }
        return if (error == AuthError.WrongCredentials) AuthError.OtherGoogleAccount else error
    }

    override suspend fun deleteUser(): AuthError? {
        val current = firebaseAuth.currentUser ?: return AuthError.Unknown
        return errorOrNull { current.delete() }
    }

    private fun publishUser() {
        _user.value = firebaseAuth.currentUser?.toAuthUser()
    }

    private suspend fun errorOrNull(request: () -> Task<*>): AuthError? =
        try {
            request().await()
            null
        } catch (e: FirebaseException) {
            e.toAuthError()
        }
}

private fun FirebaseUser.toAuthUser() = AuthUser(id = uid, email = email.orEmpty(), isEmailVerified = isEmailVerified)

internal fun FirebaseException.toAuthError(): AuthError = when (this) {
    // Weak password is a kind of "invalid credentials", so it has to be checked first.
    is FirebaseAuthWeakPasswordException -> AuthError.WeakPassword
    is FirebaseAuthInvalidCredentialsException ->
        if (errorCode == "ERROR_INVALID_EMAIL") AuthError.InvalidEmail else AuthError.WrongCredentials
    is FirebaseAuthInvalidUserException -> AuthError.WrongCredentials
    is FirebaseAuthUserCollisionException -> AuthError.EmailInUse
    is FirebaseNetworkException -> AuthError.NoInternet
    is FirebaseTooManyRequestsException -> AuthError.TooManyAttempts
    else -> AuthError.Unknown
}
