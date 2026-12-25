package com.rohitlko.swasthly.ui.auth

import android.content.ContextWrapper
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
import com.rohitlko.swasthly.data.auth.GoogleSignInResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val repository = FakeAuthRepository()
    private val googleSignIn = FakeGoogleSignIn()
    private val context = ContextWrapper(null)
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = AuthViewModel(repository, googleSignIn)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun fill(email: String, password: String, confirm: String = "") {
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
        viewModel.onConfirmPasswordChange(confirm)
    }

    @Test
    fun `log in trims email and clears the password afterwards`() = runTest {
        fill(" me@example.com ", "secret123")
        viewModel.logIn()
        assertTrue(viewModel.state.isLoading)
        advanceUntilIdle()

        assertEquals(listOf("logIn me@example.com secret123"), repository.calls)
        assertEquals(AuthFormState(), viewModel.state)
    }

    @Test
    fun `log in with bad input never reaches the server`() = runTest {
        fill("not-an-email", "")
        viewModel.logIn()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
        assertEquals(R.string.error_email_invalid, viewModel.state.emailError)
        assertEquals(R.string.error_password_empty, viewModel.state.passwordError)
    }

    @Test
    fun `log in accepts a short password so the server decides`() = runTest {
        fill("me@example.com", "short")
        viewModel.logIn()
        advanceUntilIdle()

        assertEquals(1, repository.calls.size)
    }

    @Test
    fun `sign up rejects short and mismatched passwords`() = runTest {
        fill("me@example.com", "short", "other")
        viewModel.signUp()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
        assertEquals(R.string.error_password_short, viewModel.state.passwordError)
        assertEquals(R.string.error_password_mismatch, viewModel.state.confirmPasswordError)
    }

    @Test
    fun `sign up creates the account`() = runTest {
        fill("me@example.com", "secret123", "secret123")
        viewModel.signUp()
        advanceUntilIdle()

        assertEquals(listOf("signUp me@example.com secret123"), repository.calls)
    }

    @Test
    fun `server errors show the right message and keep what was typed`() = runTest {
        val expected = mapOf(
            AuthError.WrongCredentials to R.string.error_wrong_credentials,
            AuthError.EmailInUse to R.string.error_email_in_use,
            AuthError.WeakPassword to R.string.error_weak_password,
            AuthError.NoInternet to R.string.error_no_internet,
        )
        fill("me@example.com", "secret123")
        expected.forEach { (error, message) ->
            repository.nextError = error
            viewModel.logIn()
            advanceUntilIdle()
            assertEquals(message, viewModel.state.formError)
        }
        assertEquals("me@example.com", viewModel.state.email)
        assertEquals(false, viewModel.state.isLoading)
    }

    @Test
    fun `typing clears the error`() = runTest {
        repository.nextError = AuthError.WrongCredentials
        fill("me@example.com", "secret123")
        viewModel.logIn()
        advanceUntilIdle()
        viewModel.onPasswordChange("secret1234")

        assertNull(viewModel.state.formError)
    }

    @Test
    fun `tapping twice only sends one request`() = runTest {
        fill("me@example.com", "secret123")
        viewModel.logIn()
        viewModel.logIn()
        advanceUntilIdle()

        assertEquals(1, repository.calls.size)
    }

    @Test
    fun `google login passes the token on, once`() = runTest {
        googleSignIn.result = GoogleSignInResult.Success("token")
        viewModel.continueWithGoogle(context)
        viewModel.continueWithGoogle(context)
        assertTrue(viewModel.state.isGoogleLoading)
        advanceUntilIdle()

        assertEquals(listOf("logInWithGoogle token"), repository.calls)
        assertEquals(AuthFormState(), viewModel.state)
    }

    @Test
    fun `closing the google picker shows no error and keeps the form`() = runTest {
        fill("me@example.com", "secret123")
        googleSignIn.result = GoogleSignInResult.Cancelled
        viewModel.continueWithGoogle(context)
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
        assertEquals(AuthFormState(email = "me@example.com", password = "secret123"), viewModel.state)
    }

    @Test
    fun `google errors are shown, from the picker or the server`() = runTest {
        googleSignIn.result = GoogleSignInResult.Failed(AuthError.NoGoogleAccount)
        viewModel.continueWithGoogle(context)
        advanceUntilIdle()
        assertEquals(R.string.error_no_google_account, viewModel.state.formError)

        googleSignIn.result = GoogleSignInResult.Success("token")
        repository.nextError = AuthError.NoInternet
        viewModel.continueWithGoogle(context)
        advanceUntilIdle()
        assertEquals(R.string.error_no_internet, viewModel.state.formError)
    }

    @Test
    fun `email login is blocked while google login is running`() = runTest {
        fill("me@example.com", "secret123")
        viewModel.continueWithGoogle(context)
        viewModel.logIn()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
    }
}
