package com.rohitlko.swasthly.ui.food

import androidx.lifecycle.SavedStateHandle
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.FakeFoodLogRepository
import com.rohitlko.swasthly.data.food.FakeFoodRepository
import com.rohitlko.swasthly.data.food.FakeMyFoodRepository
import com.rohitlko.swasthly.data.food.testDal
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.food.testDish
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.intakeOf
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
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModelTest {

    private val friday = LocalDate.of(2026, 12, 25)
    private val clock = TestClock(Instant.parse("2026-12-25T12:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val dal = testDal.copy(per100g = testDal.per100g!!.copy(more = mapOf(Nutrient.Iron to 3.0, Nutrient.Fibre to 7.0)))
    private val foods = FakeFoodRepository(dal)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open(log: FakeFoodLogRepository, dishes: List<Dish> = emptyList()): NutritionViewModel {
        val viewModel = NutritionViewModel(
            SavedStateHandle(mapOf(ARG_DAY to "$friday")), auth, foods, log, FakeMyFoodRepository(dishes), clock,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun NutritionViewModel.iron(days: Int = 1) = intakeOf(Nutrient.Iron, state.value.loaded!!.foods!!, days)

    @Test
    fun `food logged earlier gets its values from the built-in list`() = runTest {
        // 360 g
        assertEquals(10.8, open(FakeFoodLogRepository(testDalEntry)).iron().amount, 0.001)
    }

    @Test
    fun `a dish gets them from its ingredients, scaled to what was logged`() = runTest {
        // The whole dish has 600 calories and the iron of 360 g of dal.
        val entry = testDalEntry.copy(
            foodKey = "dish:d1", portion = "1 serving", grams = null, nutrients = Nutrients(300.0, 10.0, 40.0, 5.0),
        )
        assertEquals(5.4, open(FakeFoodLogRepository(entry), listOf(testDish)).iron().amount, 0.001)
        // A deleted dish, and one with typed numbers.
        assertEquals(1, open(FakeFoodLogRepository(entry)).iron().unknown)
        assertEquals(1, open(FakeFoodLogRepository(entry), listOf(testDish.copy(ingredients = emptyList()))).iron().unknown)
    }

    @Test
    fun `a packet borrows them from the same packet, and is unknown otherwise`() = runTest {
        val old = testDalEntry.copy(foodKey = "barcode:12345678", grams = 50.0)
        val new = old.copy(id = "e2", grams = 100.0, nutrients = old.nutrients.copy(more = mapOf(Nutrient.Iron to 4.0)))
        assertEquals(6.0, open(FakeFoodLogRepository(old, new)).iron().amount, 0.001)
        assertFalse(open(FakeFoodLogRepository(old)).iron().isKnown)
    }

    @Test
    fun `the week leaves out today and days without food`() = runTest {
        val log = FakeFoodLogRepository(
            testDalEntry,
            testDalEntry.copy(id = "e2", day = friday.minusDays(1)),
            testDalEntry.copy(id = "e3", day = friday.minusDays(7), grams = 120.0),
            testDalEntry.copy(id = "e4", day = friday.minusDays(8)),
        )
        val viewModel = open(log)
        viewModel.showWeek(true)
        runCurrent()
        val loaded = viewModel.state.value.loaded!!
        assertEquals(friday.minusDays(7) to friday.minusDays(1), loaded.from to loaded.to)
        assertEquals(2, loaded.daysWithFood)
        assertEquals((10.8 + 3.6) / 2, viewModel.iron(days = 2).amount, 0.001)

        // A day in the past is complete, so it counts.
        viewModel.choose(friday.minusDays(1))
        runCurrent()
        assertEquals(friday.minusDays(1), viewModel.state.value.loaded!!.to)
        assertEquals(1 + 1, viewModel.state.value.loaded!!.daysWithFood)
    }
}
