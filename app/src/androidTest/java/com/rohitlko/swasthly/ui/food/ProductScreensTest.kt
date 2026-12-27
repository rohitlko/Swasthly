package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.Product
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Needs the device set to US English. */
class ProductScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val food = Product("8901058851298", "Maggi Noodles", Nutrients(437.0, 10.4, 44.5, 15.7), 70.0, null).toFood()

    @Test
    fun missingProductOffersTypingAndFoundProductShowsTheCredit() {
        var state by mutableStateOf(
            FoodAmountState(
                hasFailed = true,
                barcode = "8901058851298",
                productProblem = R.string.product_offline,
                canRetry = true,
            ),
        )
        val clicks = mutableListOf<String>()
        compose.setContent {
            SwasthlyTheme {
                FoodAmountContent(state, null, {}, {}, {}, {}, {}, {}, { clicks += "type" }, { clicks += "retry" }, {})
            }
        }
        compose.onNodeWithText("Barcode 8901058851298").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("Type the numbers").performClick()

        state = FoodAmountState(
            food = food, barcode = "8901058851298", isFromOpenFoodFacts = true,
            portion = food.portions[0], quantity = "1",
        )
        compose.onNodeWithText("306 calories").assertIsDisplayed()
        compose.onNodeWithText("Data from Open Food Facts", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Numbers wrong? Correct them").performClick()
        assertEquals(listOf("retry", "type", "type"), clicks)
    }

    @Test
    fun searchCanScanOrLookUpATypedNumber() {
        var scans = 0
        var chosen = ""
        var state by mutableStateOf(FoodSearchState(query = "8901058851298", barcode = "8901058851298", results = emptyList()))
        compose.setContent {
            SwasthlyTheme {
                FoodSearchContent(state, {}, {}, { chosen = it }, {}, {}, {}, {}, {}, {}, { scans++ }, scanError = R.string.product_scan_error)
            }
        }
        compose.onNodeWithContentDescription("Scan barcode").performClick()
        compose.onNodeWithText("Couldn't scan", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Tap to look up this product").performClick()
        assertEquals(1, scans)
        assertEquals("barcode:8901058851298", chosen)
        state = state.copy(query = "8901058851299", barcode = null)
        compose.onNodeWithText("That isn't a product barcode", substring = true).assertIsDisplayed()
    }

    @Test
    fun packetNumbersCanBeTyped() {
        var state by mutableStateOf(ProductEditorState("8901058851298", isLoading = false))
        compose.setContent {
            SwasthlyTheme {
                ProductEditorContent(
                    state, { state = state.copy(form = it, moreError = null) }, { state = state.copy(moreError = R.string.product_error_more) }, {}, {},
                )
            }
        }
        compose.onNodeWithText("Name").performTextInput("Khakhra")
        compose.onNodeWithText("Calories (kcal)").performScrollTo().performTextInput("430")
        compose.onNodeWithText("430 calories").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Barcode 8901058851298").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Weights, optional").performScrollTo().performClick()
        compose.onNodeWithText("Whole pack (g)").performScrollTo().performTextInput("200")
        assertEquals(ProductForm(name = "Khakhra", calories = "430", packGrams = "200"), state.form)
        // A mistake in a folded part opens it.
        compose.onNodeWithText("Sugar (g)").assertDoesNotExist()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Sugar (g)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Enter up to 100 g for each, or leave it empty").performScrollTo().assertIsDisplayed()
    }
}
