package com.rohitlko.swasthly.ui.weight

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.weight.FakeWeightRepository
import com.rohitlko.swasthly.domain.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class WeightViewModelTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val clock = TestClock(Instant.parse("2026-12-26T07:00:00Z"))
    private val repository = FakeWeightRepository()
    private val profile = testProfile.copy(goal = Goal.Lose, weightKg = 70.0, targetWeightKg = 62.0, weeklyPaceKg = 0.5)
    private val viewModel by lazy {
        WeightViewModel(FakeAuthRepository(AuthUser("me", "me@example.com", true)), repository, clock)
    }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open() {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    @Test
    fun `saving again replaces today's weight and updates the profile`() = runTest {
        open()
        assertFalse(viewModel.state.value.isDoneToday)
        viewModel.save(69.5, profile)
        viewModel.save(69.4, profile)
        runCurrent()
        assertEquals(listOf(WeightEntry(today, 69.4)), viewModel.state.value.entries)
        assertTrue(viewModel.state.value.isDoneToday)
        assertEquals(listOf(69.5, 69.4), repository.profileWeights)
        viewModel.removeToday()
        runCurrent()
        assertFalse(viewModel.state.value.isDoneToday)
    }

    @Test
    fun `reaching the target is saved without breaking the profile`() = runTest {
        open()
        viewModel.save(61.9, profile)
        runCurrent()
        assertEquals(61.9, viewModel.state.value.latest!!.weightKg, 0.0)
        assertEquals(emptyList<Double>(), repository.profileWeights)
    }

    @Test
    fun `a new day needs a new weight`() = runTest {
        open()
        viewModel.save(69.5, profile)
        clock.now = Instant.parse("2026-12-27T07:00:00Z")
        viewModel.refreshDay()
        runCurrent()
        assertFalse(viewModel.state.value.isDoneToday)
    }

    @Test
    fun `problems are shown`() = runTest {
        repository.accepts = false
        open()
        viewModel.save(69.5, profile)
        runCurrent()
        assertEquals(R.string.error_save, viewModel.state.value.error)
        repository.entries.value = null
        runCurrent()
        assertNull(viewModel.state.value.entries)
        assertFalse(viewModel.state.value.isLoading)
    }
}
