package com.rohitlko.swasthly.ui.food

import androidx.lifecycle.SavedStateHandle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.FakeFoodLogRepository
import com.rohitlko.swasthly.data.food.FakeFoodRepository
import com.rohitlko.swasthly.data.food.FakeMyFoodRepository
import com.rohitlko.swasthly.data.food.FakeMyProductsRepository
import com.rohitlko.swasthly.data.food.FakeProductDatabase
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.testDal
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.settings.FakeCalorieSettings
import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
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
class FoodViewModelsTest {

    private val friday = LocalDate.of(2026, 12, 25)
    private val clock = TestClock(Instant.parse("2026-12-25T12:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val foods = FakeFoodRepository(testDal)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun amountScreen(log: FakeFoodLogRepository, vararg args: Pair<String, String>) =
        FoodAmountViewModel(SavedStateHandle(mapOf(ARG_DAY to "$friday", *args)), auth, foods, log, FakeMyFoodRepository(), FakeMyProductsRepository(), FakeProductDatabase(), FoodDaysLoader(log, FakeGymRepository(), FakeCalorieSettings()), clock)

    @Test
    fun `adding a food saves the amount and its nutrients`() = runTest {
        val log = FakeFoodLogRepository()
        val viewModel = amountScreen(log, ARG_MEAL to "lunch", ARG_FOOD to testDal.key)
        advanceUntilIdle()
        assertEquals("1 cup", viewModel.state.portion?.label)
        assertEquals(348.0, viewModel.state.nutrients!!.calories, 0.001)

        viewModel.onQuantityChange("1,5")
        viewModel.save()
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.state.isDone)
        assertEquals(
            testDalEntry.copy(id = "new0", createdAtMillis = clock.millis()),
            log.entries.value.single(),
        )
    }

    @Test
    fun `grams work too`() = runTest {
        val log = FakeFoodLogRepository()
        val viewModel = amountScreen(log, ARG_MEAL to "dinner", ARG_FOOD to testDal.key)
        advanceUntilIdle()
        viewModel.onPortionChange(null)
        viewModel.onQuantityChange("50")
        viewModel.save()
        advanceUntilIdle()

        val entry = log.entries.value.single()
        assertNull(entry.portion)
        assertEquals(50.0, entry.grams!!, 0.0)
        assertEquals(Nutrients(72.5, 4.3, 9.59, 2.16), entry.nutrients)
    }

    @Test
    fun `unusable amounts are refused`() = runTest {
        val log = FakeFoodLogRepository()
        val viewModel = amountScreen(log, ARG_MEAL to "lunch", ARG_FOOD to testDal.key)
        advanceUntilIdle()
        listOf("", "0", "-1", "abc", "13").forEach { // 13 cups is more than 3 kg.
            viewModel.onQuantityChange(it)
            viewModel.save()
            assertEquals(it, R.string.food_error_amount, viewModel.state.amountError)
        }
        assertTrue(log.entries.value.isEmpty())
    }

    @Test
    fun `an entry can be changed and keeps its place`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry)
        val viewModel = amountScreen(log, ARG_ENTRY to "e1")
        advanceUntilIdle()
        assertEquals("1.5", viewModel.state.quantity)
        assertEquals(Meal.Lunch, viewModel.state.meal)

        viewModel.onQuantityChange("1")
        viewModel.onMealChange(Meal.Dinner)
        viewModel.save()
        advanceUntilIdle()

        val entry = log.entries.value.single()
        assertEquals("e1", entry.id)
        assertEquals(1L, entry.createdAtMillis)
        assertEquals(Meal.Dinner, entry.meal)
        assertEquals(348.0, entry.nutrients.calories, 0.001)
    }

    @Test
    fun `an entry can be deleted, unless the server refuses`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry).apply { acceptsSaves = false }
        val viewModel = amountScreen(log, ARG_ENTRY to "e1")
        advanceUntilIdle()
        viewModel.delete()
        advanceUntilIdle()
        assertEquals(R.string.error_save, viewModel.state.saveError)
        assertFalse(viewModel.state.isDone)

        log.acceptsSaves = true
        viewModel.delete()
        advanceUntilIdle()
        assertTrue(viewModel.state.isDone)
        assertTrue(log.entries.value.isEmpty())
    }

    @Test
    fun `an entry for a food that left the list can still be changed`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry.copy(foodKey = "usda:gone"))
        val viewModel = amountScreen(log, ARG_ENTRY to "e1")
        advanceUntilIdle()
        viewModel.onQuantityChange("3")

        assertEquals(1044.0, viewModel.state.nutrients!!.calories, 0.001)
    }

    @Test
    fun `a missing entry shows an error`() = runTest {
        val viewModel = amountScreen(FakeFoodLogRepository(), ARG_ENTRY to "gone")
        advanceUntilIdle()
        assertTrue(viewModel.state.hasFailed)
    }

    @Test
    fun `search shows recent foods once, then results`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry, testDalEntry.copy(id = "e2", createdAtMillis = 2))
        val viewModel = FoodSearchViewModel(SavedStateHandle(), auth, foods, log, FakeMyFoodRepository(), clock)
        advanceUntilIdle()
        assertEquals(listOf("Dal"), viewModel.state.recent.map { it.name })
        assertEquals(145.0, viewModel.state.recent.single().calories, 0.001)

        viewModel.onQueryChange("da")
        advanceUntilIdle()
        assertEquals(listOf("Dal"), viewModel.state.results?.map { it.name })
        viewModel.onQueryChange("pizza")
        advanceUntilIdle()
        assertEquals(emptyList<FoodChoice>(), viewModel.state.results)
        viewModel.onQueryChange("")
        assertNull(viewModel.state.results)
    }

    private fun TestScope.searchScreen(log: FakeFoodLogRepository, vararg args: Pair<String, String>): FoodSearchViewModel {
        val viewModel = FoodSearchViewModel(SavedStateHandle(mapOf(*args)), auth, foods, log, FakeMyFoodRepository(), clock)
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `a recent food is added again with one tap, and can be undone`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry.copy(day = friday.minusDays(3)))
        val viewModel = searchScreen(log, ARG_DAY to "$friday", ARG_MEAL to "lunch")
        assertTrue(viewModel.state.mealFoods.isEmpty())
        val dal = viewModel.state.recent.single()
        viewModel.onMealChange(Meal.Dinner)
        viewModel.quickAdd(dal)
        viewModel.quickAdd(dal)
        advanceUntilIdle()
        val added = viewModel.state.mealFoods.single()
        assertEquals(testDalEntry.copy(id = added.id, day = friday, meal = Meal.Dinner, createdAtMillis = clock.millis()), added)
        assertEquals("Dal", viewModel.state.added!!.name)

        viewModel.undoAdd()
        advanceUntilIdle()
        assertNull(viewModel.state.added)
        assertEquals(listOf("e1"), log.entries.value.map { it.id })

        // Once the time to undo is over, it can be added twice.
        repeat(2) {
            viewModel.quickAdd(dal)
            advanceUntilIdle()
            viewModel.forgetAdded(viewModel.state.added!!)
        }
        assertEquals(2, viewModel.state.mealFoods.size)
        viewModel.undoAdd()
        advanceUntilIdle()
        assertEquals(2, viewModel.state.mealFoods.size)
    }

    @Test
    fun `a refused quick add says so and shows no tick`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry)
        val viewModel = searchScreen(log, ARG_DAY to "$friday", ARG_MEAL to "lunch")
        log.acceptsSaves = false
        viewModel.quickAdd(viewModel.state.recent.single())
        advanceUntilIdle()
        assertNull(viewModel.state.added)
        assertEquals(R.string.error_save, viewModel.state.addError)
        assertEquals(1, viewModel.state.mealFoods.size)
    }

    @Test
    fun `picking a food for a dish has no quick add`() = runTest {
        val viewModel = searchScreen(FakeFoodLogRepository(testDalEntry), ARG_TARGET to TARGET_DISH)
        assertNull(viewModel.state.recent.single().last)
    }

    @Test
    fun `plus and minus move in steps and stop at the limits`() = runTest {
        val viewModel = amountScreen(FakeFoodLogRepository(), ARG_MEAL to "lunch", ARG_FOOD to testDal.key)
        advanceUntilIdle()
        viewModel.step(isUp = true)
        assertEquals("1.5", viewModel.state.quantity)
        repeat(4) { viewModel.step(isUp = false) }
        assertEquals("0.5", viewModel.state.quantity)
        assertNull(viewModel.state.stepped(isUp = false))
        viewModel.onPortionChange(null)
        viewModel.step(isUp = false)
        assertEquals("90", viewModel.state.quantity)
        viewModel.onQuantityChange("2995")
        assertNull(viewModel.state.stepped(isUp = true))
        viewModel.onQuantityChange("abc")
        assertNull(viewModel.state.stepped(isUp = true))
    }

    @Test
    fun `shows what is left after this food, without counting a changed entry twice`() = runTest {
        val adding = amountScreen(FakeFoodLogRepository(testDalEntry), ARG_MEAL to "lunch", ARG_FOOD to testDal.key)
        val changing = amountScreen(FakeFoodLogRepository(testDalEntry), ARG_ENTRY to "e1")
        advanceUntilIdle()
        // 522 are eaten, and a cup has 348.
        assertEquals(1_900 - 522 - 348, adding.state.leftAfter(1_900))
        assertEquals(1_900 - 522, changing.state.leftAfter(1_900))
        changing.onQuantityChange("1")
        assertEquals(1_900 - 348, changing.state.leftAfter(1_900))
        adding.onQuantityChange("")
        assertNull(adding.state.leftAfter(1_900))
    }

    @Test
    fun `Today shows today's food, also after midnight`() = runTest {
        val home = DiaryViewModel(auth, FakeFoodLogRepository(testDalEntry, testDalEntry.copy(id = "e3")), FakeMyFoodRepository(), clock)
        backgroundScope.launch { home.state.collect {} }
        runCurrent()
        assertEquals(1044.0, home.state.value.total.calories, 0.001)
        clock.now = Instant.parse("2026-12-26T00:01:00Z")
        home.refreshDay()
        runCurrent()
        assertEquals(friday.plusDays(1), home.state.value.today)
        assertEquals(0.0, home.state.value.total.calories, 0.0)
    }
}
