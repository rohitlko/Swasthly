package com.rohitlko.swasthly.ui.auth

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetPasswordViewModelTest {

    private val repository = FakeAuthRepository()
    private lateinit var viewModel: ResetPasswordViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = ResetPasswordViewModel(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `sends one link to the trimmed email even when tapped twice`() = runTest {
        viewModel.onEmailChange(" me@example.com ")
        viewModel.sendLink()
        viewModel.sendLink()
        advanceUntilIdle()

        assertEquals(listOf("sendPasswordReset me@example.com"), repository.calls)
        assertTrue(viewModel.state.isSent)
    }

    @Test
    fun `bad email never reaches the server`() = runTest {
        viewModel.onEmailChange("nope")
        viewModel.sendLink()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
        assertEquals(R.string.error_email_invalid, viewModel.state.emailError)
        assertFalse(viewModel.state.isLoading)
    }

    @Test
    fun `no internet shows an error instead of claiming it was sent`() = runTest {
        repository.nextError = AuthError.NoInternet
        viewModel.onEmailChange("me@example.com")
        viewModel.sendLink()
        advanceUntilIdle()

        assertFalse(viewModel.state.isSent)
        assertEquals(R.string.error_no_internet, viewModel.state.formError)
    }
}
