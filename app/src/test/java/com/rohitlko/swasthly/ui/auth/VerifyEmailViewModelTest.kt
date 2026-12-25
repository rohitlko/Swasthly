package com.rohitlko.swasthly.ui.auth

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VerifyEmailViewModelTest {

    private val repository =
        FakeAuthRepository(AuthUser(id = "1", email = "me@example.com", isEmailVerified = false))
    private lateinit var viewModel: VerifyEmailViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = VerifyEmailViewModel(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `checking after opening the link marks the user verified`() = runTest {
        repository.linkOpened = true
        viewModel.checkNow()
        runCurrent()

        assertTrue(repository.user.value!!.isEmailVerified)
        assertNull(viewModel.state.error)
    }

    @Test
    fun `checking too early explains what to do`() = runTest {
        viewModel.checkNow()
        runCurrent()

        assertEquals(R.string.verify_not_yet, viewModel.state.error)
    }

    @Test
    fun `the automatic check never shows an error`() = runTest {
        viewModel.checkQuietly()
        runCurrent()
        repository.nextError = AuthError.NoInternet
        viewModel.checkQuietly()
        runCurrent()

        assertNull(viewModel.state.error)
    }

    @Test
    fun `resend has to wait 60 seconds, then waits again`() = runTest {
        viewModel.resend()
        runCurrent()
        assertTrue(repository.calls.isEmpty())

        advanceUntilIdle()
        assertEquals(0, viewModel.state.resendInSeconds)
        viewModel.resend()
        runCurrent()

        assertEquals(listOf("sendVerificationEmail"), repository.calls)
        assertEquals(R.string.verify_resent, viewModel.state.info)
        assertEquals(RESEND_WAIT_SECONDS, viewModel.state.resendInSeconds)
    }

    @Test
    fun `a failed resend can be tried again straight away`() = runTest {
        advanceUntilIdle()
        repository.nextError = AuthError.NoInternet
        viewModel.resend()
        runCurrent()

        assertEquals(R.string.error_no_internet, viewModel.state.error)
        assertEquals(0, viewModel.state.resendInSeconds)
    }
}
