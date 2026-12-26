package com.rohitlko.swasthly.ui.habits

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.habits.FakeHabitsRepository
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.HabitStreaks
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModelTest {

    private val everyDay = DayOfWeek.entries.toSet()
    private val friday = LocalDate.of(2026, 12, 25)
    private val clock = TestClock(Instant.parse("2026-12-25T23:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val repository = FakeHabitsRepository()
    private lateinit var viewModel: HabitsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = HabitsViewModel(auth, repository, clock)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Acts like a habits screen being open. */
    private fun TestScope.open() {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun TestScope.act(action: HabitsViewModel.() -> Unit): HabitsState {
        viewModel.action()
        runCurrent()
        return viewModel.state.value
    }

    @Test
    fun `a habit can be added, ticked, unticked, edited and deleted`() = runTest {
        open()
        var habit = act { save(null, " Walk ", everyDay) }.habits!!.single()
        assertEquals("Walk", habit.name)

        habit = act { setDone("h1", friday, true) }.habits!!.single()
        assertTrue(habit.isDone)
        assertEquals(HabitStreaks(1, 1), habit.streaks)
        assertFalse(act { setDone("h1", friday, false) }.habits!!.single().isDone)

        habit = act { save("h1", "Run", setOf(DayOfWeek.MONDAY)) }.habits!!.single()
        assertEquals("Run", habit.name)
        assertFalse(habit.isPlanned)

        assertTrue(act { delete("h1") }.habits!!.isEmpty())
    }

    @Test
    fun `the last week ends today`() = runTest {
        open()
        act { save(null, "Walk", setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) }
        val week = act { setDone("h1", friday.minusDays(1), true) }.habits!!.single().week
        assertEquals(7, week.size)
        assertEquals(listOf(HabitDay.NotPlanned, HabitDay.Done, HabitDay.Open), week.takeLast(3))
        assertEquals(HabitDay.Done, act { setDone("h1", friday, true) }.habits!!.single().week.last())
    }

    @Test
    fun `any past day can be ticked, but not the future`() = runTest {
        open()
        act { save(null, "Walk", everyDay) }
        val old = friday.minusDays(400)
        act { setDone("h1", friday.plusDays(1), true) }
        act { setDone("h1", old, true) }
        val state = act { choose(old) }

        assertTrue(state.habits!!.single().isDone)
        assertEquals(setOf(old), repository.of("me").single().doneDates)
        assertFalse(act { setDone("h1", old, false) }.habits!!.single().isDone)
        assertEquals(friday, act { choose(friday) }.shown.day)
    }

    @Test
    fun `filling a gap joins two streaks`() = runTest {
        open()
        act { save(null, "Walk", everyDay) }
        listOf(0L, 1L, 3L, 4L).forEach { act { setDone("h1", friday.minusDays(it), true) } }
        assertEquals(HabitStreaks(2, 2), viewModel.state.value.streaks)
        val state = act { setDone("h1", friday.minusDays(2), true) }
        assertEquals(HabitStreaks(5, 5), state.streaks)
        assertEquals(HabitStreaks(5, 5), state.habits!!.single().streaks)
    }

    @Test
    fun `a habit shows whether it's planned for the chosen day`() = runTest {
        open()
        act { save(null, "Swim", setOf(DayOfWeek.FRIDAY)) }
        assertTrue(viewModel.state.value.habits!!.single().isPlanned)
        assertFalse(act { choose(friday.minusDays(1)) }.habits!!.single().isPlanned)
        // Ticked before the weekdays changed: it can still be unticked.
        assertTrue(act { setDone("h1", friday.minusDays(1), true) }.habits!!.single().isPlanned)
    }

    @Test
    fun `the calendar shows how much was done, also in other months`() = runTest {
        open()
        act { save(null, "Walk", everyDay) }
        act { save(null, "Read", everyDay) }
        act { setDone("h1", friday, true) }
        assertEquals(DayShare(done = 1, planned = 2), viewModel.state.value.shares[friday])
        val november = LocalDate.of(2026, 11, 10)
        act { setDone("h2", november, true) }
        assertEquals(1, act { moveMonth(-1) }.shares[november]?.done)
        assertEquals(friday, viewModel.state.value.shown.day)
        assertTrue(act { moveMonth(1) }.shares.keys.none { it > friday })
    }

    @Test
    fun `a tick just after midnight counts for the day that was on screen`() = runTest {
        open()
        act { save(null, "Walk", everyDay) }
        clock.now = Instant.parse("2026-12-26T00:01:00Z")
        val state = act { setDone("h1", friday, true) }

        assertEquals(friday.plusDays(1), state.shown.today)
        assertFalse(state.habits!!.single().isDone)
        assertEquals(1, state.habits.single().streaks.current)
        assertTrue(act { choose(friday) }.habits!!.single().isDone)
    }

    @Test
    fun `there is room for 20 habits`() = runTest {
        open()
        repeat(25) { act { save(null, "Habit $it", everyDay) } }

        assertEquals(MAX_HABITS, repository.of("me").size)
        assertFalse(viewModel.state.value.canAdd)
        assertEquals("New name", act { save("h1", "New name", everyDay) }.habits!!.first().name)
    }

    @Test
    fun `a refused change shows an error, which the next change clears`() = runTest {
        open()
        repository.acceptsSaves = false
        assertEquals(R.string.error_save, act { save(null, "Walk", everyDay) }.error)
        repository.acceptsSaves = true
        assertEquals(null, act { save(null, "Walk", everyDay) }.error)
    }

    @Test
    fun `another account doesn't see these habits`() = runTest {
        open()
        act { save(null, "Walk", everyDay) }
        auth.user.value = AuthUser("other", "other@example.com", isEmailVerified = true)
        runCurrent()

        assertTrue(viewModel.state.value.habits!!.isEmpty())
    }
}
