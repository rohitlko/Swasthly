package com.rohitlko.swasthly.ui

import com.rohitlko.swasthly.data.account.AccountDeletion
import com.rohitlko.swasthly.data.account.Consent
import com.rohitlko.swasthly.data.account.DeletionState
import com.rohitlko.swasthly.data.account.FakeAccountData
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.settings.FakeCrashReports
import com.rohitlko.swasthly.data.steps.FakeStepsStore
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.reminders.FakeReminderAlarms
import com.rohitlko.swasthly.reminders.FakeReminderStore
import com.rohitlko.swasthly.reminders.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {

    private val me = AuthUser(id = "1", email = "me@example.com", isEmailVerified = true)
    private val googleSignIn = FakeGoogleSignIn()
    private val profiles = FakeProfileRepository()
    private val accountData = FakeAccountData()

    /** Runs only when a test says so. */
    private val deletionScope = TestScope()
    private val reminderStore = FakeReminderStore()
    private val alarms = FakeReminderAlarms()
    private val crashes = FakeCrashReports()
    private val steps = FakeStepsStore()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun session(user: AuthUser?) = FakeAuthRepository(user).let {
        val reminders = Reminders(it, reminderStore, alarms, Clock.systemUTC())
        val deletion = AccountDeletion(it, accountData, reminders, googleSignIn, crashes, steps, deletionScope)
        it to SessionViewModel(it, googleSignIn, profiles, reminders, accountData, deletion, crashes)
    }

    @Test
    fun `a saved session is known immediately so the login screen never flashes`() = runTest {
        val (_, viewModel) = session(me)

        assertEquals(SessionState.LoadingProfile, viewModel.state.value)
    }

    @Test
    fun `health data needs consent first, for new and existing users`() = runTest {
        accountData.consent.value = Consent.Missing
        val (_, viewModel) = session(me)
        listOf(ProfileStatus.Missing to SessionState.NeedsProfile(me), ProfileStatus.Found(testProfile) to SessionState.Ready(me, testProfile))
            .forEach { (status, afterwards) ->
                accountData.consent.value = Consent.Missing
                accountData.accepts = false
                profiles.status.emit(status)
                advanceUntilIdle()
                assertEquals(SessionState.NeedsConsent(me, hasFailed = false), viewModel.state.value)
                viewModel.agree(sendsCrashReports = true)
                advanceUntilIdle()
                assertEquals(SessionState.NeedsConsent(me, hasFailed = true), viewModel.state.value)
                accountData.accepts = true
                viewModel.agree(sendsCrashReports = true)
                advanceUntilIdle()
                assertEquals(afterwards, viewModel.state.value)
                assertTrue(crashes.isOn)
            }
    }

    @Test
    fun `an unknown consent locks out nobody, but starts no new profile`() = runTest {
        accountData.consent.value = Consent.Unknown
        val (_, viewModel) = session(me)
        profiles.status.emit(ProfileStatus.Found(testProfile))
        advanceUntilIdle()
        assertEquals(SessionState.Ready(me, testProfile), viewModel.state.value)
        profiles.status.emit(ProfileStatus.Missing)
        advanceUntilIdle()
        assertEquals(SessionState.ProfileUnavailable(isOffline = false), viewModel.state.value)
    }

    @Test
    fun `while deleting, nothing else is shown`() = runTest {
        val auth = FakeAuthRepository(me).apply { linkOpened = true }
        val reminders = Reminders(auth, reminderStore, alarms, Clock.systemUTC())
        val deletion = AccountDeletion(auth, accountData, reminders, googleSignIn, crashes, steps, deletionScope)
        val viewModel = SessionViewModel(auth, googleSignIn, profiles, reminders, accountData, deletion, crashes)
        profiles.status.emit(ProfileStatus.Found(testProfile))
        advanceUntilIdle()
        deletion.start()
        profiles.status.emit(ProfileStatus.Missing)
        advanceUntilIdle()
        assertEquals(SessionState.DeletingAccount, viewModel.state.value)
        deletionScope.advanceUntilIdle()
        advanceUntilIdle()
        assertEquals(SessionState.LoggedOut, viewModel.state.value)
        assertEquals(DeletionState.Done, viewModel.deletion.value)
        viewModel.dismissDeletion()
        assertEquals(DeletionState.Idle, viewModel.deletion.value)
    }

    @Test
    fun `logging out turns reminders and crash reports off`() = runTest {
        val (_, viewModel) = session(me)
        reminderStore.save(me.id, ReminderSettings(on = setOf(ReminderKind.Water)))
        crashes.turn(on = true)
        viewModel.logOut()
        advanceUntilIdle()
        assertFalse(crashes.isOn)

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
