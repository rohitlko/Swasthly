package com.rohitlko.swasthly.data.account

import com.rohitlko.swasthly.data.auth.AuthError
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.auth.FakeGoogleSignIn
import com.rohitlko.swasthly.data.settings.FakeCrashReports
import com.rohitlko.swasthly.data.steps.FakeStepsStore
import com.rohitlko.swasthly.data.steps.StepsSettings
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.reminders.FakeReminderAlarms
import com.rohitlko.swasthly.reminders.FakeReminderStore
import com.rohitlko.swasthly.reminders.Reminders
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDeletionTest {

    private val me = AuthUser("me", "me@example.com", isEmailVerified = true)
    private val auth = FakeAuthRepository(me).apply { linkOpened = true }
    private val data = FakeAccountData()
    private val store = FakeReminderStore().apply { save("me", ReminderSettings(on = setOf(ReminderKind.Water))) }
    private val google = FakeGoogleSignIn()
    private val crashes = FakeCrashReports(isOn = true)
    private val steps = FakeStepsStore().apply { save("me", StepsSettings(goal = 5_000)) }

    private fun TestScope.deletion() =
        AccountDeletion(auth, data, Reminders(auth, store, FakeReminderAlarms(), Clock.systemUTC()), google, crashes, steps, this)

    @Test
    fun `deletes the data, then the login, then what's on the phone`() = runTest {
        val deletion = deletion()
        deletion.start()
        assertEquals(DeletionState.Running, deletion.state.value)
        runCurrent()
        assertEquals(DeletionState.Done, deletion.state.value)
        assertEquals(listOf("me"), data.deleted)
        assertNull(auth.user.value)
        assertEquals(ReminderSettings(), store.load("me"))
        assertEquals(StepsSettings(), steps.load("me"))
        assertEquals(1, google.timesForgotten)
        assertFalse(crashes.isOn)
        deletion.dismiss()
        assertEquals(DeletionState.Idle, deletion.state.value)
    }

    @Test
    fun `keeps the login when some data is left, so it can be tried again`() = runTest {
        data.accepts = false
        val deletion = deletion()
        deletion.start()
        runCurrent()
        assertEquals(DeletionState.Failed, deletion.state.value)
        assertEquals(me, auth.user.value)
        assertEquals(listOf("refreshUser"), auth.calls)
        data.accepts = true
        auth.nextError = AuthError.NoInternet
        deletion.start()
        runCurrent()
        assertEquals(DeletionState.Failed, deletion.state.value)
        auth.nextError = null
        deletion.start()
        runCurrent()
        assertEquals(DeletionState.Done, deletion.state.value)
    }

    @Test
    fun `an unverified account has no data to look for`() = runTest {
        auth.linkOpened = false
        auth.user.value = me.copy(isEmailVerified = false)
        val deletion = deletion()
        deletion.start()
        runCurrent()
        assertEquals(DeletionState.Done, deletion.state.value)
        assertEquals(emptyList<String>(), data.deleted)
    }

    @Test
    fun `an email verified on another phone means there can be data`() = runTest {
        auth.user.value = me.copy(isEmailVerified = false)
        val deletion = deletion()
        deletion.start()
        runCurrent()
        assertEquals(DeletionState.Done, deletion.state.value)
        assertEquals(listOf("me"), data.deleted)
    }

    /** Fails as soon as a step adds data that account deletion doesn't know. */
    @Test
    fun `the app and the web page delete everything the rules allow to be saved`() {
        val rules = File("../firestore.rules").readText().substringAfter("match /users/{userId} {")
        assertEquals(Regex("""match /(\w+)/\{""").findAll(rules).map { it.groupValues[1] }.toSet(), COLLECTIONS.toSet())
        assertEquals(Regex("""match /settings/(\w+)""").findAll(rules).map { it.groupValues[1] }.toSet(), SETTINGS.toSet())

        val page = File("../web/public/delete-account.js").readText()
        fun list(name: String) = Regex("""const $name = \[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
            .find(page)!!.groupValues[1].split(",").map { it.trim().trim('\'') }.filter { it.isNotEmpty() }
        assertEquals(COLLECTIONS, list("COLLECTIONS"))
        assertEquals(SETTINGS, list("SETTINGS"))
    }
}
