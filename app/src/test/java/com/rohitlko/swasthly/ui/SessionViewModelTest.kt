package com.rohitlko.swasthly.ui

import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.reminders.FakeReminderAlarms
import com.rohitlko.swasthly.reminders.FakeReminderStore
import com.rohitlko.swasthly.reminders.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {

    private val me = AuthUser(id = "1", email = "me@example.com", isEmailVerified = true)
    private val googleSignIn = FakeGoogleSignIn()
    private val profiles = FakeProfileRepository()
    private val reminderStore = FakeReminderStore()
    private val alarms = FakeReminderAlarms()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun session(user: AuthUser?) = FakeAuthRepository(user).let {
        it to SessionViewModel(it, googleSignIn, profiles, Reminders(it, reminderStore, alarms, Clock.systemUTC()))
    }

    @Test
    fun `a saved session is known immediately so the login screen never flashes`() = runTest {
        val (_, viewModel) = session(me)

        assertEquals(SessionState.LoadingProfile, viewModel.state.value)
    }

    @Test
    fun `logging out turns reminders off`() = runTest {
        val (_, viewModel) = session(me)
        reminderStore.save(me.id, ReminderSettings(on = setOf(ReminderKind.Water)))
        viewModel.logOut()
        advanceUntilIdle()

        assertEquals(ReminderSettings(), reminderStore.load(me.id))
        assertEquals(1, alarms.hidden)
    }

    @Test
    fun `starts logged out when there is no saved session`() = runTest {
        val (_, viewModel) = session(null)
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut, viewModel.state.value)
    }

    @Test
    fun `an unverified user never reaches the database`() = runTest {
        val unverified = me.copy(isEmailVerified = false)
        val (_, viewModel) = session(unverified)
        advanceUntilIdle()

        assertEquals(SessionState.VerifyEmail(unverified), viewModel.state.value)
        assertTrue(profiles.observedUsers.isEmpty())
    }

    @Test
    fun `each profile status opens the right screen`() = runTest {
        val (_, viewModel) = session(me)
        val expected = mapOf(
            ProfileStatus.Missing to SessionState.NeedsProfile(me),
            ProfileStatus.Offline to SessionState.ProfileUnavailable(isOffline = true),
            ProfileStatus.Failed to SessionState.ProfileUnavailable(isOffline = false),
            ProfileStatus.Found(testProfile) to SessionState.Ready(me, testProfile),
        )
        expected.forEach { (status, state) ->
            profiles.status.emit(status)
            advanceUntilIdle()
            assertEquals(state, viewModel.state.value)
        }
    }

    @Test
    fun `try again loads the profile again`() = runTest {
        val (auth, viewModel) = session(me)
        auth.linkOpened = true
        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(listOf("1", "1"), profiles.observedUsers)
    }

    @Test
    fun `logging out clears the user and the chosen Google account`() = runTest {
        val (_, viewModel) = session(me)
        profiles.status.emit(ProfileStatus.Found(testProfile))
        advanceUntilIdle()
        viewModel.logOut()
        advanceUntilIdle()

        assertEquals(1, googleSignIn.timesForgotten)
        assertEquals(SessionState.LoggedOut, viewModel.state.value)
    }
}
