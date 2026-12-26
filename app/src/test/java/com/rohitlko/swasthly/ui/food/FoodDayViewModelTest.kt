package com.rohitlko.swasthly.ui.food

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.FakeFoodLogRepository
import com.rohitlko.swasthly.data.food.FakeMyFoodRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.food.testDish
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.gym.chestDay
import com.rohitlko.swasthly.data.settings.FakeCalorieSettings
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.SavedDay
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class FoodDayViewModelTest {

    private val friday = LocalDate.of(2026, 12, 25)
    private val thursday = friday.minusDays(1)
    private val clock = TestClock(Instant.parse("2026-12-25T12:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val log = FakeFoodLogRepository(testDalEntry, testDalEntry.copy(id = "e2", day = thursday, meal = Meal.Dinner))
    private val gym = FakeGymRepository()
    private val settings = FakeCalorieSettings()
    private val myFood = FakeMyFoodRepository()
    private lateinit var viewModel: FoodDayViewModel

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open() {
        viewModel = FoodDayViewModel(auth, log, FoodDaysLoader(log, gym, settings), settings, myFood, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun TestScope.act(action: FoodDayViewModel.() -> Unit): FoodDayState {
        viewModel.action()
        runCurrent()
        return viewModel.state.value
    }

    private fun workout(calories: Int?) =
        SavedDay(friday, "w1", "Chest", chestDay.exercises.map { DayExercise(it, isDone = true) }, null, calories)

    @Test
    fun `shows the pictures chosen for dishes, also after a change`() = runTest {
        open()
        assertTrue(viewModel.state.value.pictures.isEmpty())
        myFood.dishes.value = listOf(testDish, testDish.copy(id = "d2", picture = "🍲"))
        runCurrent()
        assertEquals(mapOf("dish:d2" to "🍲"), viewModel.state.value.pictures)
        // The diary itself doesn't need them.
        myFood.dishes.value = null
        runCurrent()
        assertTrue(viewModel.state.value.pictures.isEmpty())
    }

    @Test
    fun `moves between days, but not into the future`() = runTest {
        open()
        assertEquals(522.0, viewModel.state.value.days.eatenOn(friday)!!.calories, 0.001)
        assertEquals(thursday, act { choose(thursday) }.shown.day)
        assertEquals(thursday, act { choose(friday.plusDays(1)) }.shown.day)
        clock.now = Instant.parse("2026-12-26T00:01:00Z")
        assertEquals(thursday, act { refreshDay() }.shown.day)
        assertEquals(friday.plusDays(1), act { choose(friday.plusDays(1)) }.shown.day)
    }

    @Test
    fun `burnt calories only count when the user wants that`() = runTest {
        gym.days.value = listOf(workout(182))
        open()
        assertEquals(CaloriesLeft(1_900, 522, 0, false), viewModel.state.value.days.caloriesOn(friday, 1_900))
        settings.addsBurnt.value = true
        runCurrent()
        val days = viewModel.state.value.days
        assertEquals(1_560, days.caloriesOn(friday, 1_900)!!.left)
        assertEquals(1_378, days.caloriesOn(thursday, 1_900)!!.left)
    }

    @Test
    fun `no number is shown when one is missing`() = runTest {
        settings.addsBurnt.value = true
        gym.days.value = null
        open()
        assertNull(viewModel.state.value.days.caloriesOn(friday, 1_900))
        gym.days.value = listOf(workout(null))
        runCurrent()
        assertNull(viewModel.state.value.days.caloriesOn(friday, 1_900))
        // The day before had no workout.
        assertEquals(1_378, viewModel.state.value.days.caloriesOn(thursday, 1_900)!!.left)
    }

    @Test
    fun `a month is only loaded once the calendar is open`() = runTest {
        open()
        val early = LocalDate.of(2026, 12, 1)
        assertNull(viewModel.state.value.days.eatenOn(early))
        assertEquals(0.0, act { openCalendar(true) }.days.eatenOn(early)!!.calories, 0.0)
        val state = act { moveMonth(-1) }
        assertEquals(friday, state.shown.day)
        assertEquals(0.0, state.days.eatenOn(LocalDate.of(2026, 11, 5))!!.calories, 0.0)
    }

    @Test
    fun `a deleted food can be brought back to its place`() = runTest {
        open()
        val before = viewModel.state.value.days
        val deleted = act { delete(testDalEntry) }
        assertEquals(testDalEntry, deleted.deleted)
        assertEquals(emptyList<Any>(), deleted.days.foods[friday])
        val back = act { undoDelete() }
        assertNull(back.deleted)
        assertEquals(before, back.days)

        act { delete(testDalEntry) }
        assertNull(act { forgetDeleted(testDalEntry) }.deleted)
        assertEquals(emptyList<Any>(), act { undoDelete() }.days.foods[friday])
    }

    @Test
    fun `a refused delete keeps the food and says so`() = runTest {
        log.acceptsSaves = false
        open()
        val state = act { delete(testDalEntry) }
        assertNull(state.deleted)
        assertEquals(R.string.error_save, state.error)
        assertEquals(listOf(testDalEntry), state.days.foods[friday])
    }

    @Test
    fun `copies a meal from the day before, once`() = runTest {
        open()
        assertEquals(1, act { copyFromDayBefore(Meal.Breakfast) }.days.foods[friday]!!.size)
        val state = act {
            copyFromDayBefore(Meal.Dinner)
            copyFromDayBefore(Meal.Dinner)
        }
        val copies = state.days.foods[friday]!!.filter { it.meal == Meal.Dinner }
        assertEquals(testDalEntry.copy(id = copies.single().id, meal = Meal.Dinner, createdAtMillis = clock.millis()), copies.single())
        assertEquals(1, state.days.foods[thursday]!!.size)
    }
}
