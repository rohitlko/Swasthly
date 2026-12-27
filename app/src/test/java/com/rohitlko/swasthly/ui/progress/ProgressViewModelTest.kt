package com.rohitlko.swasthly.ui.progress

import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.FakeFoodLogRepository
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.habits.FakeHabitsRepository
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.water.FakeWaterRepository
import com.rohitlko.swasthly.data.weight.FakeWeightRepository
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.ui.weight.WeightCalendarViewModel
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
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModelTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val clock = TestClock(Instant.parse("2026-12-26T08:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val weights = FakeWeightRepository()
    private val water = FakeWaterRepository()
    private val profile = testProfile.copy(goal = Goal.Lose, weightKg = 70.0, targetWeightKg = 62.0, weeklyPaceKg = 0.5)
    private val viewModel by lazy {
        ProgressViewModel(
            auth, weights, FakeFoodLogRepository(testDalEntry), FakeGymRepository(), water, FakeHabitsRepository(), clock,
        )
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
    fun `loads the period and moves through time, but not into the future`() = runTest {
        water.add("me", today, 500)
        water.add("me", today.minusWeeks(1), 700)
        open()
        val state = viewModel.state.value
        assertEquals(Load.Ready(listOf(testDalEntry)), state.food)
        assertEquals(Load.Ready(WaterRecord(mapOf(today to 500, today.minusWeeks(1) to 700), null)), state.water)
        viewModel.goForward()
        viewModel.goBack()
        runCurrent()
        assertEquals(1, viewModel.state.value.period.back)
        assertEquals(Load.Ready(WaterRecord(mapOf(today.minusWeeks(1) to 700), null)), viewModel.state.value.water)
        assertEquals(Load.Ready(emptyList<Any>()), viewModel.state.value.food)
        viewModel.setRange(ProgressRange.Month)
        runCurrent()
        assertEquals(0, viewModel.state.value.period.back)
        assertEquals(2, (viewModel.state.value.water as Load.Ready).data.mlPerDay.size)
    }

    @Test
    fun `the overview counts only its own days`() = runTest {
        water.add("me", today.minusDays(1), 500)
        water.add("me", today.minusWeeks(1), 700)
        open()
        val overview = viewModel.state.value.overview()!!
        // Water yesterday, and food on the day of the entry.
        assertEquals(setOf(today.minusDays(1), testDalEntry.day).size, overview.loggedDays)
        assertEquals(6, overview.days)
        assertEquals(0, overview.workouts)
        weights.entries.value = null
        runCurrent()
        assertEquals(null, viewModel.state.value.overview()!!.loggedDays)
    }

    @Test
    fun `one problem doesn't hide the other cards`() = runTest {
        weights.entries.value = null
        open()
        assertEquals(Load.Failed, viewModel.state.value.weights)
        assertEquals(Load.Ready(listOf(testDalEntry)), viewModel.state.value.food)
    }

    private fun TestScope.calendar() = WeightCalendarViewModel(auth, weights, clock).also {
        backgroundScope.launch { it.state.collect {} }
        runCurrent()
    }

    @Test
    fun `the calendar shows a month and corrects old days without touching the profile`() = runTest {
        weights.entries.value = listOf(WeightEntry(today.minusDays(1), 69.5), WeightEntry(today.minusDays(3), 70.0))
        val calendar = calendar()
        assertEquals(69.5, calendar.state.value.weights!![today.minusDays(1)])
        calendar.save(today.minusDays(2), 69.8, profile)
        runCurrent()
        assertEquals(3, calendar.state.value.weights!!.size)
        assertEquals(emptyList<Double>(), weights.profileWeights)
        calendar.save(today.minusDays(1), 69.4, profile)
        calendar.save(today, 69.3, profile)
        runCurrent()
        assertEquals(listOf(69.4, 69.3), weights.profileWeights)
        calendar.remove(today)
        runCurrent()
        assertEquals(null, calendar.state.value.weights!![today])
        calendar.moveMonth(1)
        runCurrent()
        assertEquals(YearMonth.of(2026, 12), calendar.state.value.month)
        calendar.moveMonth(-1)
        runCurrent()
        assertEquals(YearMonth.of(2026, 11), calendar.state.value.month)
    }

    @Test
    fun `a first weight for an old day leaves the profile alone`() = runTest {
        calendar().save(today.minusDays(20), 80.0, profile)
        runCurrent()
        assertEquals(emptyList<Double>(), weights.profileWeights)
    }
}
