package com.rohitlko.swasthly.ui.water

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.water.FakeWaterRepository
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
class WaterViewModelTest {

    private val clock = TestClock(Instant.parse("2026-12-25T23:00:00Z"))
    private val day = LocalDate.of(2026, 12, 25)
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val repository = FakeWaterRepository()
    private lateinit var viewModel: WaterViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = WaterViewModel(auth, repository, clock)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Acts like the Home screen being open. */
    private fun TestScope.open() {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun TestScope.act(action: WaterViewModel.() -> Unit): WaterState {
        viewModel.action()
        runCurrent()
        return viewModel.state.value
    }

    @Test
    fun `drinks add up and can be undone one by one`() = runTest {
        open()
        assertEquals(0, viewModel.state.value.totalMl)
        assertFalse(viewModel.state.value.canUndo)

        act { add(250) }
        assertEquals(750, act { add(500) }.totalMl)
        assertEquals(250, act { undo() }.totalMl)
        val state = act { undo() }
        assertEquals(0, state.totalMl)
        assertFalse(state.canUndo)
        assertEquals(0, act { undo() }.totalMl)
    }

    @Test
    fun `a refused drink shows an error and can't be undone`() = runTest {
        open()
        repository.acceptsSaves = false
        val state = act { add(250) }

        assertEquals(R.string.error_save, state.error)
        assertEquals(0, state.totalMl)
        assertFalse(state.canUndo)
    }

    @Test
    fun `a refused undo can be tried again`() = runTest {
        open()
        act { add(250) }
        repository.acceptsSaves = false
        assertTrue(act { undo() }.canUndo)

        repository.acceptsSaves = true
        val state = act { undo() }
        assertEquals(0, state.totalMl)
        assertNull(state.error)
    }

    @Test
    fun `after midnight the total starts again and yesterday is kept`() = runTest {
        open()
        act { add(500) }
        clock.now = Instant.parse("2026-12-26T00:01:00Z")

        val state = act { refreshDay() }
        assertEquals(0, state.totalMl)
        assertFalse(state.canUndo)
        assertEquals(500, repository.totals.value["me 2026-12-25"])
    }

    @Test
    fun `a drink added after midnight counts for the new day even if the app stayed open`() = runTest {
        open()
        repeat(5) { act { add(2_000) } }
        clock.now = Instant.parse("2026-12-26T00:01:00Z")

        assertEquals(250, act { add(250) }.totalMl)
        assertEquals(10_000, repository.totals.value["me 2026-12-25"])
    }

    @Test
    fun `there is a daily limit`() = runTest {
        open()
        repeat(5) { act { add(2_000) } }
        val state = act { add(1) }

        assertEquals(10_000, state.totalMl)
        assertEquals(R.string.water_error_too_much, state.error)
    }

    @Test
    fun `an older day has its own total and undo`() = runTest {
        open()
        act { add(250) }
        val old = act { choose(day.minusDays(10)) }
        assertEquals(0, old.totalMl)
        assertFalse(old.canUndo)
        assertEquals(500, act { add(500) }.totalMl)
        assertEquals(500, repository.totals.value["me 2026-12-15"])
        assertEquals(250, act { choose(day) }.totalMl)
        assertEquals(day, act { choose(day.plusDays(1)) }.shown.day)
    }

    @Test
    fun `a total can be corrected`() = runTest {
        open()
        act { add(500) }
        val state = act { setTotal(1_750) }
        assertEquals(1_750, state.totalMl)
        assertFalse(state.canUndo)
        assertEquals(0, act { setTotal(0) }.totalMl)
        assertEquals(0, act { setTotal(10_001) }.totalMl)
        repository.acceptsSaves = false
        assertEquals(R.string.error_save, act { setTotal(300) }.error)
        assertEquals(0, viewModel.state.value.totalMl)
    }

    @Test
    fun `the calendar loads the month on screen`() = runTest {
        open()
        backgroundScope.launch { viewModel.month.collect {} }
        act { choose(day.minusMonths(1)) }
        act { add(750) }
        assertEquals(WaterDays(mapOf(day.minusMonths(1) to 750), isLoading = false), viewModel.month.value)
        act { moveMonth(1) }
        assertEquals(day.minusMonths(1), viewModel.state.value.shown.day)
        // The month that slides away keeps its rings.
        assertEquals(WaterDays(mapOf(day.minusMonths(1) to 750), isLoading = false), viewModel.month.value)
    }

    @Test
    fun `the week follows the chosen day, also into the month before`() = runTest {
        open()
        backgroundScope.launch { viewModel.week.collect {} }
        val first = LocalDate.of(2026, 12, 1)
        act { choose(first.minusDays(6)) }
        act { add(500) }
        act { choose(first) }
        assertEquals(500, viewModel.week.value.totals[first.minusDays(6)])
        act { add(250) }
        assertEquals(250, viewModel.week.value.totals[first])
        // Browsing the calendar changes nothing here.
        val before = viewModel.week.value
        act { moveMonth(-3) }
        assertEquals(before, viewModel.week.value)
        act { undo() }
        assertEquals(0, viewModel.week.value.totals[first] ?: 0)
    }

    @Test
    fun `the goal can be changed and reset`() = runTest {
        open()
        assertEquals(3_000, act { setGoal(3_000) }.customGoalMl)
        assertNull(act { setGoal(null) }.customGoalMl)
    }

    @Test
    fun `another account sees its own water and nothing to undo`() = runTest {
        open()
        act { add(250) }
        auth.user.value = AuthUser("other", "other@example.com", isEmailVerified = true)
        runCurrent()

        assertEquals(0, viewModel.state.value.totalMl)
        assertFalse(viewModel.state.value.canUndo)
    }
}
