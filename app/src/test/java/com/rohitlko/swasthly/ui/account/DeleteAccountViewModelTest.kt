package com.rohitlko.swasthly.ui.account

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.account.AccountDeletion
import com.rohitlko.swasthly.data.account.FakeAccountData
import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
import com.rohitlko.swasthly.data.settings.FakeCrashReports
import com.rohitlko.swasthly.data.steps.FakeStepsStore
import com.rohitlko.swasthly.reminders.FakeReminderAlarms
import com.rohitlko.swasthly.reminders.FakeReminderStore
import com.rohitlko.swasthly.reminders.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteAccountViewModelTest {

    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true)).apply { linkOpened = true }
    private val data = FakeAccountData()
    private val google = FakeGoogleSignIn()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): DeleteAccountViewModel {
        val reminders = Reminders(auth, FakeReminderStore(), FakeReminderAlarms(), Clock.systemUTC())
        return DeleteAccountViewModel(auth, google, AccountDeletion(auth, data, reminders, google, FakeCrashReports(), FakeStepsStore(), this))
    }

    @Test
    fun `nothing happens without the tick and the right password`() = runTest {
        val viewModel = viewModel()
        viewModel.setPassword("secret123")
        viewModel.deleteWithPassword()
        runCurrent()
        assertEquals(emptyList<String>(), auth.calls)

        viewModel.setUnderstands(true)
        auth.nextError = AuthError.WrongCredentials
        viewModel.deleteWithPassword()
        runCurrent()
        assertEquals(R.string.delete_wrong_password, viewModel.state.passwordError)
        assertFalse(viewModel.state.isBusy)
        assertEquals(emptyList<String>(), data.deleted)

        viewModel.setPassword("")
        viewModel.deleteWithPassword()
        assertEquals(R.string.error_password_empty, viewModel.state.passwordError)
    }

    @Test
    fun `the right password deletes everything`() = runTest {
        val viewModel = viewModel()
        viewModel.setUnderstands(true)
        viewModel.setPassword("secret123")
        viewModel.deleteWithPassword()
        runCurrent()
        assertEquals(listOf("confirmPassword secret123", "refreshUser", "deleteUser"), auth.calls)
        assertEquals("", viewModel.state.password)
        assertEquals(listOf("me"), data.deleted)
    }
}
