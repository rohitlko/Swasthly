package com.rohitlko.swasthly.ui.steps

import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.steps.FakeStepsSource
import com.rohitlko.swasthly.data.steps.FakeStepsStore
import com.rohitlko.swasthly.data.steps.StepsAvailability
import com.rohitlko.swasthly.data.steps.StepsSettings
import com.rohitlko.swasthly.domain.StepsAverage
import com.rohitlko.swasthly.domain.averageSteps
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class StepsViewModelTest {

    private val clock = TestClock(Instant.parse("2026-12-28T12:00:00Z"))
    private val today = LocalDate.of(2026, 12, 28)
    private val source = FakeStepsSource()
    private val store = FakeStepsStore()
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val viewModel by lazy { StepsViewModel(auth, source, store, clock) }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.act(action: StepsViewModel.() -> Unit): StepsState {
        viewModel.action()
        runCurrent()
        return viewModel.state.value
    }

    private fun connected(goal: Int = 8_000) {
        store.save("me", StepsSettings(connectedOn = today, goal = goal))
    }

    @Test
    fun `each phone gets the help that fits`() = runTest {
        source.availability = StepsAvailability.Impossible
        assertEquals(StepsAccess.Impossible, act { refresh() }.access)
        assertFalse(viewModel.state.value.isOnHome)
        source.availability = StepsAvailability.CanBeInstalled
        assertEquals(StepsAccess.NeedsInstall, act { refresh() }.access)
        assertTrue(viewModel.state.value.isOnHome)
        source.availability = StepsAvailability.Installed
        assertEquals(StepsAccess.NeedsPermission, act { refresh() }.access)
        // Nothing is read before the user connects, even if Health Connect would allow it.
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `asks only when it isn't allowed yet`() = runTest {
        source.allowed = false
        source.steps = mapOf(today to 500)
        var questions = 0
        act { connect { questions++ } }
        assertEquals(1, questions)
        assertTrue(act { onAnswer(isAllowed = false) }.wasRefused)
        source.allowed = true
        val state = act { connect { questions++ } }
        assertEquals(1, questions)
        assertFalse(state.wasRefused)
        assertEquals(StepsAccess.Connected, state.access)
        assertEquals(500, state.stepsToday)
        assertEquals(today, store.load("me").connectedOn)
    }

    @Test
    fun `turning it on in Health Connect after saying no is enough`() = runTest {
        source.allowed = false
        act { onAnswer(isAllowed = false) }
        assertEquals(StepsAccess.NeedsPermission, act { refresh() }.access)
        source.allowed = true
        assertEquals(StepsAccess.Connected, act { refresh() }.access)
        assertFalse(viewModel.state.value.wasRefused)
    }

    @Test
    fun `not now hides the card until steps are connected, and keeps the goal`() = runTest {
        connected(goal = 6_000)
        source.steps = mapOf(today to 500)
        act { refresh() }
        val state = act { hide() }
        assertFalse(state.isOnHome)
        assertEquals(StepsAccess.NeedsPermission, state.access)
        assertTrue(state.days.isEmpty())
        val asked = source.asked.size
        act { refresh() }
        assertEquals(asked, source.asked.size)
        val back = act { connect {} }
        assertTrue(back.isOnHome)
        assertEquals(6_000, back.goal)
    }

    @Test
    fun `access taken back in Health Connect asks again, and coming back works`() = runTest {
        connected()
        source.steps = mapOf(today to 500)
        act { refresh() }
        source.allowed = false
        val state = act { refresh() }
        assertEquals(StepsAccess.NeedsPermission, state.access)
        assertNull(state.stepsToday)
        // It doesn't jump back and forth while checking again.
        viewModel.refresh()
        assertEquals(StepsAccess.NeedsPermission, viewModel.state.value.access)
        source.allowed = true
        assertEquals(500, act { refresh() }.stepsToday)
        assertEquals(StepsAccess.Connected, viewModel.state.value.access)
    }

    @Test
    fun `a failed read keeps what was there`() = runTest {
        connected()
        source.steps = mapOf(today to 500)
        act { refresh() }
        source.steps = null
        assertTrue(act { refresh() }.hasFailed)
        assertEquals(500, viewModel.state.value.stepsToday)
        source.steps = mapOf(today to 600)
        assertFalse(act { refresh() }.hasFailed)
        assertEquals(600, viewModel.state.value.stepsToday)
    }

    @Test
    fun `never asks for days Health Connect doesn't share`() = runTest {
        connected()
        val oldest = LocalDate.of(2026, 11, 29)
        assertEquals(oldest, act { refresh() }.firstDay)
        act { moveMonth(-3) }
        act { choose(LocalDate.of(2026, 6, 1)) }
        assertTrue(source.asked.isNotEmpty())
        assertTrue(source.asked.all { it.start >= oldest && it.start <= it.endInclusive && it.endInclusive == today })
        assertNull(viewModel.state.value.steps)
    }

    @Test
    fun `an unknown day is no zero`() = runTest {
        connected()
        source.steps = mapOf(today to 700)
        assertNull(act { choose(today.minusDays(1)) }.steps)
        assertEquals(700, viewModel.state.value.stepsToday)
    }

    @Test
    fun `confetti falls once a day, and not for a smaller goal`() = runTest {
        connected()
        source.steps = mapOf(today to 7_999)
        act { refresh() }
        assertEquals(0, act { celebrate() }.goalsReached)
        source.steps = mapOf(today to 8_000)
        act { refresh() }
        assertEquals(1, act { celebrate() }.goalsReached)
        assertEquals(1, act { celebrate() }.goalsReached)
        clock.now = clock.now.plusSeconds(86_400)
        source.steps = mapOf(today.plusDays(1) to 5_000)
        act { refresh() }
        act { setGoal(5_000) }
        assertEquals(1, act { celebrate() }.goalsReached)
        assertEquals(5_000, viewModel.state.value.goal)
        assertEquals(5_000, act { setGoal(0) }.goal)
    }

    @Test
    fun `another account on this phone starts without steps`() = runTest {
        store.save("somebody else", StepsSettings(connectedOn = today))
        assertEquals(StepsAccess.NeedsPermission, act { refresh() }.access)
    }

    @Test
    fun `the average leaves out today and other months`() {
        val days = mapOf(today to 1, today.minusDays(1) to 4_000, today.minusDays(2) to 6_001, LocalDate.of(2026, 11, 30) to 9_000)
        assertEquals(StepsAverage(5_001, 2), averageSteps(days, YearMonth.of(2026, 12), today))
        assertNull(averageSteps(days, YearMonth.of(2026, 10), today))
    }
}
