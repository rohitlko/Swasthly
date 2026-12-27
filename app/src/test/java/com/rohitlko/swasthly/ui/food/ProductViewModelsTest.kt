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
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.ProductLookup
import com.rohitlko.swasthly.data.food.barcodeKey
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.food.testNoodles
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.settings.FakeCalorieSettings
import com.rohitlko.swasthly.domain.Nutrient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class ProductViewModelsTest {

    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val key = barcodeKey(testNoodles.barcode)
    private val found = ProductLookup.Found(testNoodles)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun amount(
        database: FakeProductDatabase,
        own: FakeMyProductsRepository = FakeMyProductsRepository(),
        vararg entries: FoodEntry,
    ) = FoodAmountViewModel(
        SavedStateHandle(mapOf(ARG_DAY to "2026-12-25", ARG_MEAL to "snack", ARG_FOOD to key)),
        auth, FakeFoodRepository(), FakeFoodLogRepository(*entries), FakeMyFoodRepository(), own, database,
        FoodDaysLoader(FakeFoodLogRepository(), FakeGymRepository(), FakeCalorieSettings()),
        TestClock(Instant.parse("2026-12-25T12:00:00Z")),
    )

    private fun editor(database: FakeProductDatabase, own: FakeMyProductsRepository) = ProductEditorViewModel(
        SavedStateHandle(mapOf(ARG_BARCODE to testNoodles.barcode)), auth, own, database,
    )

    @Test
    fun `optional values can be typed, and known vitamins stay`() = runTest {
        val known = testNoodles.copy(per100g = testNoodles.per100g.copy(more = mapOf(Nutrient.Iron to 2.0, Nutrient.Salt to 1.1)))
        val own = FakeMyProductsRepository(known)
        val viewModel = editor(FakeProductDatabase(found), own)
        advanceUntilIdle()
        assertEquals(mapOf(Nutrient.Salt to "1.1"), viewModel.state.form.more)
        viewModel.onChange(viewModel.state.form.copy(more = mapOf(Nutrient.Salt to "", Nutrient.Fibre to "120")))
        viewModel.save()
        assertEquals(R.string.product_error_more, viewModel.state.moreError)
        viewModel.onChange(viewModel.state.form.copy(more = mapOf(Nutrient.Salt to "", Nutrient.Fibre to "2.5")))
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.state.isDone)
        assertEquals(mapOf(Nutrient.Fibre to 2.5, Nutrient.Iron to 2.0), own.observe("me", testNoodles.barcode).first()!!.per100g.more)
    }

    @Test
    fun `a scanned product shows its serving and the credit`() = runTest {
        val viewModel = amount(FakeProductDatabase(found))
        advanceUntilIdle()
        assertTrue(viewModel.state.isFromOpenFoodFacts)
        assertEquals("1 serving", viewModel.state.portion?.label)
        assertEquals(305.9, viewModel.state.nutrients!!.calories, 0.001)
    }

    @Test
    fun `the user's own numbers win, without the credit`() = runTest {
        val own = FakeMyProductsRepository(testNoodles.copy(name = "Mine"))
        val viewModel = amount(FakeProductDatabase(found), own)
        advanceUntilIdle()
        assertEquals("Mine", viewModel.state.food?.name)
        assertFalse(viewModel.state.isFromOpenFoodFacts)
    }

    @Test
    fun `corrected numbers show up and keep the amount, and removing them goes back`() = runTest {
        val own = FakeMyProductsRepository()
        val viewModel = amount(FakeProductDatabase(found), own)
        advanceUntilIdle()
        viewModel.onQuantityChange("2")
        own.save("me", testNoodles.copy(servingGrams = 100.0))
        advanceUntilIdle()
        assertEquals("2", viewModel.state.quantity)
        assertEquals(874.0, viewModel.state.nutrients!!.calories, 0.001)

        own.delete("me", testNoodles.barcode)
        advanceUntilIdle()
        assertTrue(viewModel.state.isFromOpenFoodFacts)
        assertEquals(611.8, viewModel.state.nutrients!!.calories, 0.001)
    }

    @Test
    fun `a missing product can be typed, and then it can be logged`() = runTest {
        val own = FakeMyProductsRepository()
        val viewModel = amount(FakeProductDatabase(), own)
        advanceUntilIdle()
        assertEquals(R.string.product_not_found, viewModel.state.productProblem)
        assertFalse(viewModel.state.canRetry)

        own.save("me", testNoodles)
        advanceUntilIdle()
        assertNull(viewModel.state.productProblem)
        assertEquals("1", viewModel.state.quantity)
        assertEquals(305.9, viewModel.state.nutrients!!.calories, 0.001)
    }

    @Test
    fun `without internet, trying again works`() = runTest {
        val database = FakeProductDatabase(ProductLookup.Failed)
        val viewModel = amount(database)
        advanceUntilIdle()
        assertEquals(R.string.product_offline, viewModel.state.productProblem)
        assertTrue(viewModel.state.canRetry)

        database.answer = found
        viewModel.retry()
        advanceUntilIdle()
        assertEquals("Maggi Noodles", viewModel.state.food?.name)
    }

    @Test
    fun `without internet, a product logged lately still works`() = runTest {
        val logged = testDalEntry.copy(foodKey = key, name = "Maggi Noodles")
        val viewModel = amount(FakeProductDatabase(ProductLookup.Failed), FakeMyProductsRepository(), logged)
        advanceUntilIdle()
        assertEquals("Maggi Noodles", viewModel.state.food?.name)
        assertNull(viewModel.state.productProblem)
    }

    @Test
    fun `the editor starts with what is known and saves`() = runTest {
        val own = FakeMyProductsRepository()
        val viewModel = editor(FakeProductDatabase(found), own)
        advanceUntilIdle()
        assertEquals("437", viewModel.state.form.calories)
        assertFalse(viewModel.state.isOwn)
        viewModel.onChange(viewModel.state.form.copy(calories = "430,5", packGrams = ""))
        assertTrue(viewModel.state.hasChanges)
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.state.isDone)
        assertEquals(
            testNoodles.copy(per100g = testNoodles.per100g.copy(calories = 430.5), packGrams = null),
            own.product.value,
        )
        val again = editor(FakeProductDatabase(found), own)
        advanceUntilIdle()
        assertTrue(again.state.isOwn)
    }

    @Test
    fun `the editor refuses missing and impossible numbers`() = runTest {
        val own = FakeMyProductsRepository()
        val viewModel = editor(FakeProductDatabase(ProductLookup.Incomplete("Tea")), own)
        advanceUntilIdle()
        assertEquals(ProductForm(name = "Tea"), viewModel.state.form)
        val good = ProductForm("Tea", "50", "1", "10", "0")
        listOf(
            good.copy(fat = ""), good.copy(calories = "1545"), good.copy(protein = "-1"), good.copy(carbs = "106"),
        ).forEach {
            viewModel.onChange(it)
            viewModel.save()
            assertEquals("$it", R.string.product_error_numbers, viewModel.state.numbersError)
        }
        // An optional number has its own message, so the user looks in the right place.
        viewModel.onChange(good.copy(more = mapOf(Nutrient.Sugar to "150", Nutrient.Salt to "")))
        viewModel.save()
        assertEquals(R.string.product_error_more, viewModel.state.moreError)
        assertNull(viewModel.state.numbersError)
        viewModel.onChange(good.copy(servingGrams = "0"))
        viewModel.save()
        assertEquals(R.string.dish_error_serving_weight, viewModel.state.weightError)
        viewModel.onChange(good.copy(name = " "))
        viewModel.save()
        assertEquals(R.string.my_food_error_name, viewModel.state.nameError)
        advanceUntilIdle()
        assertNull(own.product.value)
    }
}
