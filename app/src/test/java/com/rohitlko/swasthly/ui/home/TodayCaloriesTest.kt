package com.rohitlko.swasthly.ui.home

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.gym.chestDay
import com.rohitlko.swasthly.data.settings.CalorieSettingsRepository
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.food.DiaryState
import com.rohitlko.swasthly.ui.gym.GymState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TodayCaloriesTest {

    private val today = LocalDate.of(2026, 12, 28)
    private val diary = DiaryState(today, isLoading = false, entries = listOf(entry(400.4), entry(300.3)))
    private val off = CalorieSettingsState(isLoading = false, addsBurnt = false)
    private val on = off.copy(addsBurnt = true)

    private fun entry(calories: Double) = FoodEntry(
        id = "", day = today, meal = Meal.Lunch, foodKey = "usda:1", name = "Dal", portion = null,
        quantity = 100.0, grams = 100.0, nutrients = Nutrients(calories, 10.0, 20.0, 5.0), createdAtMillis = 1,
    )

    private fun gym(isDone: Boolean, calories: Int?) = GymState(
        today = today,
        isLoading = false,
        plans = mapOf(
            today to DayPlan(
                today, "w1", "Chest", chestDay.exercises.map { DayExercise(it, isDone) }, true, null, calories,
            ),
        ),
    )

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `puts food, workout and setting together`() {
        val shown = todayCalories(2_000, diary, gym(true, 210), on)
        assertEquals(CaloriesLeft(2_000, 701, 210, true), shown.calories)
        assertEquals(20.0, shown.eaten!!.protein, 0.0)
        assertEquals(1_299, todayCalories(2_000, diary, gym(true, 210), off).calories!!.left)
    }

    @Test
    fun `a rest day or an untouched workout burns nothing`() {
        assertEquals(0, todayCalories(2_000, diary, GymState(today, isLoading = false), on).calories!!.burnt)
        assertEquals(0, todayCalories(2_000, diary, gym(false, null), on).calories!!.burnt)
    }

    @Test
    fun `a missing number is never shown as a wrong result`() {
        assertTrue(todayCalories(2_000, DiaryState(today), gym(true, 210), off).isLoading)
        assertTrue(todayCalories(2_000, diary, GymState(today), off).isLoading)
        assertNull(todayCalories(2_000, diary.copy(entries = null), gym(true, 210), off).calories)
        assertNull(todayCalories(2_000, diary, gym(true, 210), off.copy(addsBurnt = null)).calories)
        val failed = GymState(today, isLoading = false, hasFailed = true)
        assertNull(todayCalories(2_000, diary, failed, on).calories)
        assertNull(todayCalories(2_000, diary, gym(true, null), on).calories)
    }

    @Test
    fun `without the workout, what's left is still right when burnt calories aren't added`() {
        val shown = todayCalories(2_000, diary, GymState(today, isLoading = false, hasFailed = true), off)
        assertEquals(1_299, shown.calories!!.left)
        assertFalse(shown.knowsBurnt)
    }

    @Test
    fun `yesterday's workout isn't added to a new day`() {
        val newDay = diary.copy(today = today.plusDays(1), day = today.plusDays(1))
        assertNull(todayCalories(2_000, newDay, gym(true, 210), on).calories)
    }

    private class FakeSettings : CalorieSettingsRepository {
        val saved = MutableStateFlow<Boolean?>(false)
        var accepts = true
        override fun observeAddsBurnt(userId: String) = saved
        override suspend fun setAddsBurnt(userId: String, addsBurnt: Boolean): Boolean {
            if (accepts) saved.value = addsBurnt
            return accepts
        }
    }

    @Test
    fun `the setting starts off, can be changed, and shows problems`() = runTest {
        val repository = FakeSettings()
        val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
        val viewModel = CalorieSettingsViewModel(auth, repository)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        assertEquals(off, viewModel.state.value)
        viewModel.setAddsBurnt(true)
        runCurrent()
        assertEquals(on, viewModel.state.value)
        repository.accepts = false
        viewModel.setAddsBurnt(false)
        runCurrent()
        assertEquals(on.copy(error = R.string.error_save), viewModel.state.value)
    }
}
