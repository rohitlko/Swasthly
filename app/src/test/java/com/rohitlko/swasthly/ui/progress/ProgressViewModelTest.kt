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
import com.rohitlko.swasthly.data.steps.FakeStepsSource
import com.rohitlko.swasthly.data.steps.FakeStepsStore
import com.rohitlko.swasthly.data.steps.StepsSettings
import com.rohitlko.swasthly.data.water.FakeWaterRepository
import com.rohitlko.swasthly.data.weight.FakeWeightRepository
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.isCountedBefore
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    private val steps = FakeStepsSource()
    private val stepsStore = FakeStepsStore()
    private val profile = testProfile.copy(goal = Goal.Lose, weightKg = 70.0, targetWeightKg = 62.0, weeklyPaceKg = 0.5)
    private val viewModel by lazy {
        ProgressViewModel(
            auth, weights, FakeFoodLogRepository(testDalEntry), FakeGymRepository(), water, FakeHabitsRepository(), steps, stepsStore, clock,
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

    @Test
    fun `steps are only there when connected, and never ask for too old days`() = runTest {
        open()
        assertNull(viewModel.state.value.steps)
        assertTrue(steps.asked.isEmpty())
        val firstDay = LocalDate.of(2026, 11, 27)
        stepsStore.save("me", StepsSettings(connectedOn = today, goal = 6_000))
        steps.steps = mapOf(today to 700)
        // Connected on another page, and then back here.
        viewModel.refreshDay()
        runCurrent()
        assertEquals(Load.Ready(StepsHistory(mapOf(today to 700), 6_000, firstDay)), viewModel.state.value.steps)
        steps.steps = mapOf(today to 900)
        viewModel.refreshDay()
        runCurrent()
        assertEquals(900, (viewModel.state.value.steps as Load.Ready).data.perDay[today])
        viewModel.setRange(ProgressRange.ThreeMonths)
        runCurrent()
        val asked = steps.asked.size
        viewModel.goBack()
        runCurrent()
        assertEquals(Load.Ready(StepsHistory(emptyMap(), 6_000, firstDay)), viewModel.state.value.steps)
        assertEquals(asked, steps.asked.size)
        assertTrue(steps.asked.all { it.start >= firstDay && it.endInclusive <= today })
        viewModel.goToToday()
        steps.steps = null
        viewModel.refreshDay()
        runCurrent()
        assertEquals(Load.Failed, viewModel.state.value.steps)
        steps.allowed = false
        viewModel.refreshDay()
        runCurrent()
        assertNull(viewModel.state.value.steps)
    }

    @Test
    fun `compares only with a time in which steps were counted from the start`() {
        val before = Dates(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20))
        assertTrue(mapOf(before.from.minusDays(1) to 5, before.from to 5).isCountedBefore(before))
        // Connected that morning, or later in the week.
        assertFalse(mapOf(before.from to 5, before.to to 5).isCountedBefore(before))
        assertFalse(mapOf(before.to to 5).isCountedBefore(before))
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
    fun `the weight page has the newest weights, the chart and any month`() = runTest {
        weights.entries.value = listOf(0L, 5, 60, 80, 200).map { WeightEntry(today.minusDays(it), 70 + it / 10.0) }
        val calendar = calendar()
        with(calendar.state.value) {
            assertEquals(70.0, newest.latest!!.weightKg, 0.0)
            assertEquals(today.minusDays(200), first!!.day)
            assertEquals(2, history.entries!!.size)
            assertEquals(2, weights!!.size)
        }
        calendar.setRange(ProgressRange.ThreeMonths)
        runCurrent()
        assertEquals(ProgressRange.ThreeMonths, calendar.state.value.history.range)
        assertEquals(4, calendar.state.value.history.entries!!.size)
        // October, further back than the shorter chart goes.
        calendar.setRange(ProgressRange.Month)
        calendar.moveMonth(-2)
        runCurrent()
        assertEquals(setOf(today.minusDays(60), today.minusDays(80)), calendar.state.value.weights!!.keys)
        weights.entries.value = null
        runCurrent()
        assertEquals(null, calendar.state.value.weights)
        assertEquals(false, calendar.state.value.isLoading)
    }

    @Test
    fun `a first weight for an old day leaves the profile alone`() = runTest {
        calendar().save(today.minusDays(20), 80.0, profile)
        runCurrent()
        assertEquals(emptyList<Double>(), weights.profileWeights)
    }
}
