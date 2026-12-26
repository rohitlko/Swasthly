package com.rohitlko.swasthly.ui.account

import com.rohitlko.swasthly.data.account.FakeAccountData
import com.rohitlko.swasthly.data.account.UserFiles
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.settings.FakeCrashReports
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
class PrivacyViewModelTest {

    private val data = FakeAccountData()
    private val crashes = FakeCrashReports()
    private val written = mutableMapOf<String, String>()
    private val removed = mutableListOf<String>()
    private var canWrite = true
    private val files = object : UserFiles {
        override suspend fun write(address: String, text: String): Boolean {
            if (canWrite) written[address] = text
            return canWrite
        }

        override suspend fun remove(address: String) {
            removed += address
        }
    }
    private lateinit var viewModel: PrivacyViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
        viewModel = PrivacyViewModel(auth, data, files, crashes, Clock.systemUTC())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads, lets the user pick a place, then saves`() = runTest {
        viewModel.download()
        assertEquals(Download.Loading, viewModel.state.download)
        runCurrent()
        assertEquals(Download.Loaded, viewModel.state.download)
        viewModel.onPickerOpened()
        viewModel.onPlacePicked("file")
        runCurrent()
        assertEquals(Download.Saved, viewModel.state.download)
        assertTrue(written.getValue("file").contains("me@example.com"))
        assertTrue(removed.isEmpty())
    }

    @Test
    fun `without internet nothing is picked or saved`() = runTest {
        data.accepts = false
        viewModel.download()
        runCurrent()
        assertEquals(Download.Failed, viewModel.state.download)
        assertFalse(viewModel.state.isBusy)
    }

    @Test
    fun `going back is not a failure`() = runTest {
        viewModel.download()
        runCurrent()
        viewModel.onPlacePicked(null)
        assertEquals(Download.Idle, viewModel.state.download)
    }

    @Test
    fun `leaves no empty file behind`() = runTest {
        canWrite = false
        viewModel.download()
        runCurrent()
        viewModel.onPlacePicked("full")
        runCurrent()
        assertEquals(Download.Failed, viewModel.state.download)
        // Android closed the app while the user was choosing: there is no text any more.
        canWrite = true
        viewModel.onPlacePicked("late")
        runCurrent()
        assertEquals(Download.Failed, viewModel.state.download)
        assertEquals(listOf("full", "late"), removed)
        assertTrue(written.isEmpty())
    }

    @Test
    fun `crash reports are off until turned on`() {
        assertFalse(viewModel.state.sendsCrashReports)
        viewModel.setCrashReports(true)
        assertTrue(viewModel.state.sendsCrashReports && crashes.isOn)
        viewModel.setCrashReports(false)
        assertFalse(viewModel.state.sendsCrashReports || crashes.isOn)
    }
}
