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
import com.rohitlko.swasthly.data.food.testDish
import com.rohitlko.swasthly.data.food.testMeal
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.settings.FakeCalorieSettings
import com.rohitlko.swasthly.domain.Nutrients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class MyFoodViewModelsTest {

    private val clock = TestClock(Instant.parse("2026-12-25T12:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val foods = FakeFoodRepository(testDal)
    private val dal = testDalEntry.toAmount()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun args(vararg args: Pair<String, String>) = SavedStateHandle(mapOf(*args))

    private fun dishEditor(repository: FakeMyFoodRepository, vararg args: Pair<String, String>) =
        DishEditorViewModel(args(*args), auth, repository, clock)

    private fun mealEditor(
        repository: FakeMyFoodRepository,
        log: FakeFoodLogRepository,
        vararg args: Pair<String, String>,
    ) = MealEditorViewModel(args(*args), auth, repository, log, clock)

    @Test
    fun `a dish adds up its ingredients`() = runTest {
        val repository = FakeMyFoodRepository()
        val viewModel = dishEditor(repository)
        viewModel.onPicked(dal, null)
        viewModel.onPicked(dal, null)
        viewModel.onChange(viewModel.state.form.copy(name = " Dal ", servings = "4", cookedGrams = "1000"))
        assertEquals(261.0, viewModel.state.form.perServing!!.calories, 0.001)
        viewModel.save()
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.state.isDone)
        val dish = repository.dishes.value!!.single()
        assertEquals("Dal", dish.name)
        assertEquals(1044.0, dish.nutrients.calories, 0.001)
        assertEquals(4.0, dish.servings, 0.0)
        assertEquals(1000.0, dish.cookedGrams!!, 0.0)
    }

    @Test
    fun `picking with an index replaces that ingredient`() {
        val viewModel = dishEditor(FakeMyFoodRepository())
        viewModel.onPicked(dal, null)
        viewModel.onPicked(dal.copy(name = "Rice"), null)
        viewModel.onPicked(dal.copy(name = "Lentils"), 0)
        assertEquals(listOf("Lentils", "Rice"), viewModel.state.form.ingredients.map { it.name })
    }

    @Test
    fun `typed numbers are for one serving`() = runTest {
        val repository = FakeMyFoodRepository()
        val viewModel = dishEditor(repository)
        viewModel.onChange(DishForm("Thali", usesIngredients = false, calories = "650", protein = "20,5"))
        viewModel.save()
        advanceUntilIdle()

        val dish = repository.dishes.value!!.single()
        assertEquals(Nutrients(650.0, 20.5, 0.0, 0.0), dish.nutrients)
        assertEquals(1.0, dish.servings, 0.0)
        assertNull(dish.cookedGrams)
    }

    @Test
    fun `mistakes are pointed out and nothing is saved`() = runTest {
        val repository = FakeMyFoodRepository()
        val viewModel = dishEditor(repository)
        viewModel.save()
        assertEquals(
            DishErrors(R.string.my_food_error_name, R.string.dish_error_ingredients, R.string.dish_error_servings),
            viewModel.state.errors,
        )
        val good = DishForm("Dal", ingredients = listOf(dal), servings = "2")
        listOf("0", "-1", "101", "x").forEach {
            viewModel.onChange(good.copy(servings = it))
            viewModel.save()
            assertEquals(it, R.string.dish_error_servings, viewModel.state.errors.servings)
        }
        viewModel.onChange(good.copy(cookedGrams = "0"))
        viewModel.save()
        assertEquals(R.string.dish_error_weight, viewModel.state.errors.weight)
        listOf("", "-5", "10001").forEach {
            viewModel.onChange(DishForm("Thali", usesIngredients = false, calories = it))
            viewModel.save()
            assertEquals(it, R.string.dish_error_numbers, viewModel.state.errors.numbers)
        }
        advanceUntilIdle()
        assertTrue(repository.dishes.value!!.isEmpty())
    }

    @Test
    fun `a dish can be changed and deleted, and only real changes count`() = runTest {
        val repository = FakeMyFoodRepository(listOf(testDish))
        val viewModel = dishEditor(repository, ARG_ID to "d1")
        advanceUntilIdle()
        val form = viewModel.state.form
        assertEquals("2", form.servings)
        viewModel.onChange(form.copy(name = "Poha"))
        assertTrue(viewModel.state.hasChanges)
        viewModel.onChange(form)
        assertFalse(viewModel.state.hasChanges)

        repository.acceptsSaves = false
        viewModel.delete()
        advanceUntilIdle()
        assertEquals(R.string.error_save, viewModel.state.errors.save)
        repository.acceptsSaves = true
        viewModel.delete()
        advanceUntilIdle()
        assertTrue(repository.dishes.value!!.isEmpty())
    }

    @Test
    fun `a meal from the diary can be saved`() = runTest {
        val repository = FakeMyFoodRepository()
        val log = FakeFoodLogRepository(testDalEntry, testDalEntry.copy(id = "e2", meal = Meal.Dinner))
        val viewModel = mealEditor(repository, log, ARG_DAY to "2026-12-25", ARG_MEAL to "lunch")
        advanceUntilIdle()
        assertEquals(listOf(dal), viewModel.state.items)
        viewModel.save()
        assertEquals(R.string.my_food_error_name, viewModel.state.nameError)
        viewModel.onNameChange("Lunch")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(listOf(dal), repository.meals.value!!.single().items)
    }

    @Test
    fun `a saved meal can lose foods, but not all of them`() = runTest {
        val repository = FakeMyFoodRepository(listOf(testDish), listOf(testMeal))
        val viewModel = mealEditor(repository, FakeFoodLogRepository(), ARG_ID to "m1")
        advanceUntilIdle()
        assertEquals(600.0, viewModel.state.items[1].nutrients.calories, 0.001)
        val before = viewModel.state.items
        viewModel.remove(0)
        viewModel.restore(before[0], 0)
        assertEquals(before, viewModel.state.items)
        viewModel.remove(0)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(listOf("My poha"), repository.meals.value!!.single().items.map { it.name })

        val again = mealEditor(repository, FakeFoodLogRepository(), ARG_ID to "m1")
        advanceUntilIdle()
        again.remove(0)
        again.save()
        assertEquals(R.string.meal_error_empty, again.state.itemsError)
    }

    private fun search(
        repository: FakeMyFoodRepository,
        log: FakeFoodLogRepository,
        vararg args: Pair<String, String>,
    ) = FoodSearchViewModel(args(*args), auth, foods, log, repository, clock)

    @Test
    fun `a saved meal is logged in one tap, with today's version of the dish`() = runTest {
        val log = FakeFoodLogRepository()
        val repository = FakeMyFoodRepository(listOf(testDish), listOf(testMeal))
        val viewModel = search(repository, log, ARG_DAY to "2026-12-25", ARG_MEAL to "dinner")
        advanceUntilIdle()
        val meal = viewModel.state.meals.single()
        viewModel.addMeal(meal)
        viewModel.addMeal(meal)
        advanceUntilIdle()

        assertEquals("Usual lunch", viewModel.state.added!!.name)
        assertEquals(listOf("Dal", "My poha"), log.entries.value.map { it.name })
        assertEquals(listOf(Meal.Dinner, Meal.Dinner), log.entries.value.map { it.meal })
        assertEquals(600.0, log.entries.value[1].nutrients.calories, 0.001)

        viewModel.undoAdd()
        advanceUntilIdle()
        assertTrue(log.entries.value.isEmpty())
    }

    @Test
    fun `search finds dishes and meals, and forgets deleted dishes`() = runTest {
        val log = FakeFoodLogRepository(testDalEntry.copy(foodKey = "dish:d1", name = "My poha", grams = null))
        val repository = FakeMyFoodRepository(listOf(testDish), listOf(testMeal))
        val viewModel = search(repository, log, ARG_DAY to "2026-12-25", ARG_MEAL to "dinner")
        advanceUntilIdle()
        assertEquals(listOf(FoodChoice("dish:d1", "My poha", 300.0, isDish = true)), viewModel.state.recent)

        viewModel.onQueryChange("poha")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.dishes.size)
        assertTrue(viewModel.state.meals.isEmpty())
        viewModel.onQueryChange("lun")
        assertEquals(1, viewModel.state.meals.size)

        repository.dishes.value = emptyList()
        advanceUntilIdle()
        assertTrue(viewModel.state.recent.isEmpty())
    }

    @Test
    fun `ingredients can't be dishes, and saved meals can't be inside meals`() = runTest {
        val repository = FakeMyFoodRepository(listOf(testDish), listOf(testMeal))
        val log = FakeFoodLogRepository(testDalEntry.copy(foodKey = "dish:d1"))
        val forDish = search(repository, log, ARG_TARGET to TARGET_DISH)
        val forMeal = search(repository, log, ARG_TARGET to TARGET_MEAL)
        advanceUntilIdle()

        assertTrue(forDish.state.dishes.isEmpty() && forDish.state.recent.isEmpty())
        assertEquals(1, forMeal.state.dishes.size)
        assertTrue(forDish.state.meals.isEmpty() && forMeal.state.meals.isEmpty())
        assertFalse(forMeal.state.isLogging)
    }

    private fun amount(
        log: FakeFoodLogRepository,
        repository: FakeMyFoodRepository,
        vararg args: Pair<String, String>,
    ) = FoodAmountViewModel(
        args(*args), auth, foods, log, repository, FakeMyProductsRepository(), FakeProductDatabase(), FoodDaysLoader(log, FakeGymRepository(), FakeCalorieSettings()), clock,
    )

    @Test
    fun `picking returns the amount instead of logging it`() = runTest {
        val log = FakeFoodLogRepository()
        val viewModel = amount(
            log, FakeMyFoodRepository(),
            ARG_FOOD to testDal.key, ARG_PORTION to "1 cup", ARG_QUANTITY to "1.5", ARG_INDEX to "0",
        )
        advanceUntilIdle()
        assertFalse(viewModel.state.asksForMeal)
        assertEquals("1.5", viewModel.state.quantity)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(dal, viewModel.state.picked)
        assertTrue(log.entries.value.isEmpty())
    }

    @Test
    fun `changing a dish doesn't change what was logged`() = runTest {
        val logged = testDish.toFood().let { food ->
            testDalEntry.copy(
                foodKey = food.key, name = food.name, portion = "1 serving", quantity = 1.0,
                grams = 300.0, nutrients = Nutrients(300.0, 10.0, 40.0, 5.0),
            )
        }
        val changed = testDish.copy(nutrients = Nutrients(9000.0, 1.0, 1.0, 1.0))
        val log = FakeFoodLogRepository(logged)
        val viewModel =
            amount(log, FakeMyFoodRepository(listOf(changed)), ARG_DAY to "2026-12-25", ARG_ENTRY to "e1")
        advanceUntilIdle()
        viewModel.onQuantityChange("2")
        assertEquals(600.0, viewModel.state.nutrients!!.calories, 0.001)
    }

    @Test
    fun `my food shows dishes and meals, or says loading failed`() = runTest {
        val repository = FakeMyFoodRepository(listOf(testDish), listOf(testMeal))
        val viewModel = MyFoodViewModel(auth, repository)
        backgroundScope.launch { viewModel.state.collect {} }
        advanceUntilIdle()
        assertEquals(1122.0, viewModel.state.value.meals!!.single().nutrients.calories, 0.001)

        repository.dishes.value = null
        advanceUntilIdle()
        assertNull(viewModel.state.value.dishes)
        assertFalse(viewModel.state.value.isLoading)
    }
}
