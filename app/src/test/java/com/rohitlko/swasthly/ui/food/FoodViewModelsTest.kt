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
import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
        FoodAmountViewModel(SavedStateHandle(mapOf(ARG_DAY to "$friday", *args)), auth, foods, log, FakeMyFoodRepository(), FakeMyProductsRepository(), FakeProductDatabase(), clock)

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

    @Test
    fun `the diary adds up a day and moves between days, but not into the future`() = runTest {
        val yesterday = testDalEntry.copy(id = "e2", day = friday.minusDays(1))
        val log = FakeFoodLogRepository(testDalEntry, testDalEntry.copy(id = "e3"), yesterday)
        val viewModel = DiaryViewModel(auth, log, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        assertEquals(1044.0, viewModel.state.value.total.calories, 0.001)

        viewModel.previousDay()
        runCurrent()
        assertEquals(friday.minusDays(1), viewModel.state.value.day)
        assertEquals(522.0, viewModel.state.value.total.calories, 0.001)

        viewModel.nextDay()
        viewModel.nextDay()
        runCurrent()
        assertEquals(friday, viewModel.state.value.day)
    }

    @Test
    fun `today follows midnight, but a chosen day stays`() = runTest {
        val home = DiaryViewModel(auth, FakeFoodLogRepository(testDalEntry), clock)
        val diary = DiaryViewModel(auth, FakeFoodLogRepository(testDalEntry), clock)
        backgroundScope.launch { home.state.collect {} }
        backgroundScope.launch { diary.state.collect {} }
        diary.previousDay()
        clock.now = Instant.parse("2026-12-26T00:01:00Z")
        home.refreshDay()
        diary.refreshDay()
        runCurrent()

        assertEquals(friday.plusDays(1), home.state.value.day)
        assertEquals(0.0, home.state.value.total.calories, 0.0)
        assertEquals(friday.minusDays(1), diary.state.value.day)
    }
}
