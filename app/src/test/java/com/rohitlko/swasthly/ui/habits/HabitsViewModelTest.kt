package com.rohitlko.swasthly.ui.habits

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.habits.FakeHabitsRepository
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.domain.DayShare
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
        var habit = act { save(null, HabitDetails("Walk", everyDay)) }.habits!!.single()
        assertEquals("Walk", habit.name)

        habit = act { setDone("h1", friday, true) }.habits!!.single()
        assertTrue(habit.isDone)
        assertEquals(HabitStreaks(1, 1), habit.streaks)
        assertFalse(act { setDone("h1", friday, false) }.habits!!.single().isDone)

        habit = act { save("h1", HabitDetails("Run", setOf(DayOfWeek.MONDAY))) }.habits!!.single()
        assertEquals("Run", habit.name)
        assertFalse(habit.isPlanned)

        assertTrue(act { delete("h1") }.habits!!.isEmpty())
    }

    @Test
    fun `any past day can be ticked, but not the future`() = runTest {
        open()
        act { save(null, HabitDetails("Walk", everyDay)) }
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
        act { save(null, HabitDetails("Walk", everyDay)) }
        listOf(0L, 1L, 3L, 4L).forEach { act { setDone("h1", friday.minusDays(it), true) } }
        assertEquals(HabitStreaks(2, 2), viewModel.state.value.streaks)
        val state = act { setDone("h1", friday.minusDays(2), true) }
        assertEquals(HabitStreaks(5, 5), state.streaks)
        assertEquals(HabitStreaks(5, 5), state.habits!!.single().streaks)
    }

    @Test
    fun `a habit shows whether it's planned for the chosen day`() = runTest {
        open()
        act { save(null, HabitDetails("Swim", setOf(DayOfWeek.FRIDAY))) }
        assertTrue(viewModel.state.value.habits!!.single().isPlanned)
        assertFalse(act { choose(friday.minusDays(1)) }.habits!!.single().isPlanned)
        // Ticked before the weekdays changed: it can still be unticked.
        assertTrue(act { setDone("h1", friday.minusDays(1), true) }.habits!!.single().isPlanned)
    }

    @Test
    fun `the calendar shows how much was done, also in other months`() = runTest {
        open()
        act { save(null, HabitDetails("Walk", everyDay)) }
        act { save(null, HabitDetails("Read", everyDay)) }
        act { setDone("h1", friday, true) }
        assertEquals(DayShare(done = 1, planned = 2), viewModel.state.value.shareOf(friday))
        val november = LocalDate.of(2026, 11, 10)
        act { setDone("h2", november, true) }
        assertEquals(1, act { moveMonth(-1) }.shareOf(november)?.done)
        assertEquals(friday, viewModel.state.value.shown.day)
        assertEquals(null, act { moveMonth(1) }.shareOf(friday.plusDays(1)))
    }

    @Test
    fun `a tick just after midnight counts for the day that was on screen`() = runTest {
        open()
        act { save(null, HabitDetails("Walk", everyDay)) }
        clock.now = Instant.parse("2026-12-26T00:01:00Z")
        val state = act { setDone("h1", friday, true) }

        assertEquals(friday.plusDays(1), state.shown.today)
        assertFalse(state.habits!!.single().isDone)
        assertEquals(1, state.habits.single().streaks.current)
        assertTrue(act { choose(friday) }.habits!!.single().isDone)
    }

    @Test
    fun `an amount completes the day once the target is reached`() = runTest {
        open()
        act { save(null, HabitDetails("Read", everyDay, target = 20, unit = "pages")) }
        val halfway = act { setAmount("h1", friday, 15) }.habits!!.single()
        assertFalse(halfway.isDone)
        assertEquals(15, halfway.habit.amountOn(friday))
        assertTrue(act { setAmount("h1", friday, 20) }.habits!!.single().isDone)
        assertFalse(act { setAmount("h1", friday, 5) }.habits!!.single().isDone)

        // Older days too, but not the future or impossible numbers.
        act { setAmount("h1", friday.minusDays(40), 25) }
        act { setAmount("h1", friday.plusDays(1), 25) }
        act { setAmount("h1", friday, -1) }
        assertEquals(setOf(friday.minusDays(40)), repository.of("me").single().doneDates)
        assertEquals(5, repository.of("me").single().amountOn(friday))
    }

    @Test
    fun `a new target counts from today on`() = runTest {
        open()
        val read = HabitDetails("Read", everyDay, target = 20)
        act { save(null, read) }
        act { setAmount("h1", friday.minusDays(1), 20) }
        act { setAmount("h1", friday, 20) }
        assertFalse(act { save("h1", read.copy(target = 30)) }.habits!!.single().isDone)
        assertEquals(setOf(friday.minusDays(1)), repository.of("me").single().doneDates)
        assertTrue(act { save("h1", read.copy(target = 10)) }.habits!!.single().isDone)
    }

    @Test
    fun `a day ticked before there was a target stays done`() = runTest {
        open()
        act { save(null, HabitDetails("Read", everyDay)) }
        act { setDone("h1", friday, true) }
        val habit = act { save("h1", HabitDetails("Read", everyDay, target = 20)) }.habits!!.single()
        assertTrue(habit.isDone)
        assertEquals(20, habit.habit.amountOn(friday))
    }

    @Test
    fun `there is room for 20 habits`() = runTest {
        open()
        repeat(25) { act { save(null, HabitDetails("Habit $it", everyDay)) } }

        assertEquals(MAX_HABITS, repository.of("me").size)
        assertFalse(viewModel.state.value.canAdd)
        assertEquals("New name", act { save("h1", HabitDetails("New name", everyDay)) }.habits!!.first().name)
    }

    @Test
    fun `a refused change shows an error, which the next change clears`() = runTest {
        open()
        repository.acceptsSaves = false
        assertEquals(R.string.error_save, act { save(null, HabitDetails("Walk", everyDay)) }.error)
        repository.acceptsSaves = true
        assertEquals(null, act { save(null, HabitDetails("Walk", everyDay)) }.error)
    }

    @Test
    fun `another account doesn't see these habits`() = runTest {
        open()
        act { save(null, HabitDetails("Walk", everyDay)) }
        auth.user.value = AuthUser("other", "other@example.com", isEmailVerified = true)
        runCurrent()

        assertTrue(viewModel.state.value.habits!!.isEmpty())
    }
}
