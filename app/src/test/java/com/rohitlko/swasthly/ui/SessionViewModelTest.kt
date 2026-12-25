package com.rohitlko.swasthly.ui

import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {

    private val googleSignIn = FakeGoogleSignIn()
    private val me = AuthUser(id = "1", email = "me@example.com", isEmailVerified = true)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a saved session is known immediately so the login screen never flashes`() = runTest {
        val viewModel = SessionViewModel(FakeAuthRepository(initialUser = me), googleSignIn)

        assertEquals(me, viewModel.user.value)
    }

    @Test
    fun `starts logged out when there is no saved session`() = runTest {
        val viewModel = SessionViewModel(FakeAuthRepository(), googleSignIn)
        advanceUntilIdle()

        assertNull(viewModel.user.value)
    }

    @Test
    fun `logging in updates the user`() = runTest {
        val repository = FakeAuthRepository()
        val viewModel = SessionViewModel(repository, googleSignIn)
        repository.logIn("me@example.com", "secret123")
        advanceUntilIdle()

        assertEquals("me@example.com", viewModel.user.value?.email)
    }

    @Test
    fun `logging out clears the user and the chosen Google account`() = runTest {
        val viewModel = SessionViewModel(FakeAuthRepository(initialUser = me), googleSignIn)
        viewModel.logOut()
        advanceUntilIdle()

        assertEquals(1, googleSignIn.timesForgotten)
        assertNull(viewModel.user.value)
    }
}
