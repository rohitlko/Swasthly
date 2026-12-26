package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.rohitlko.swasthly.data.food.Food
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Needs the device set to US English. */
class FoodScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val dal = Food(
        "usda:1", "Dal", Nutrients(145.0, 8.6, 19.17, 4.31), 
        listOf(Portion("1 cup", 240.0, Nutrients(348.0, 20.64, 46.0, 10.34))),
    )

    @Test
    fun amountUpdatesTheCalories() {
        var state by mutableStateOf(
            FoodAmountState(food = dal, meal = Meal.Lunch, portion = dal.portions[0], quantity = "1"),
        )
        compose.setContent {
            SwasthlyTheme {
                FoodAmountContent(
                    state = state,
                    onPortionChange = { state = state.copy(portion = it, quantity = "100") },
                    onQuantityChange = { state = state.copy(quantity = it) },
                    onMealChange = { state = state.copy(meal = it) },
                    onSave = {},
                    onDelete = {},
                    onEditProduct = {},
                    onRetry = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("348 calories").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("1.5")
        compose.onNodeWithText("522 calories").assertIsDisplayed()
        compose.onNodeWithText("31 g").assertIsDisplayed()
        compose.onNodeWithText("Weigh it in grams").performScrollTo().performClick()
        compose.onNodeWithText("145 calories").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dinner").performScrollTo().performClick()
        assertEquals(Meal.Dinner, state.meal)
    }

    @Test
    fun searchShowsRecentThenResults() {
        val choice = FoodChoice("usda:1", "Dal", 145.0)
        var state by mutableStateOf(FoodSearchState(recent = listOf(choice)))
        var chosen = ""
        compose.setContent {
            SwasthlyTheme {
                FoodSearchContent(
                    state = state,
                    onQueryChange = {
                        val found = listOf(choice.copy(name = "Dal makhani")).filter { _ -> it == "dal" }
                        state = state.copy(query = it, results = found)
                    },
                    onChoose = { chosen = it },
                    onAddMeal = {},
                    onOpenMyFood = {},
                    onBack = {},
                    onScan = {},
                    scanError = null,
                )
            }
        }
        compose.onNodeWithText("Recent").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("dal")
        compose.onNodeWithText("Recent").assertDoesNotExist()
        compose.onNodeWithText("Dal makhani").performClick()
        assertEquals("usda:1", chosen)
        compose.onNode(hasSetTextAction()).performTextReplacement("xyz")
        compose.onNodeWithText("No foods found", substring = true).assertIsDisplayed()
    }

    @Test
    fun diaryGroupsFoodByMeal() {
        val entry = FoodEntry(
            "e1", today, Meal.Lunch, "usda:1", "Dal", "1 cup", 1.5, 360.0,
            Nutrients(522.0, 31.0, 69.0, 15.5), 1,
        )
        val state = DiaryState(today, isLoading = false, entries = listOf(entry))
        var edited = ""
        var added: Meal? = null
        var saved: Meal? = null
        compose.setContent {
            SwasthlyTheme {
                FoodDiaryContent(state, {}, {}, { added = it }, { edited = it.id }, { saved = it }, {}, {})
            }
        }
        compose.onNodeWithContentDescription("Next").assertIsNotEnabled()
        compose.onNodeWithText("1.5 × 1 cup").performScrollTo().performClick()
        assertEquals("e1", edited)
        compose.onNodeWithText("Save as meal").performScrollTo().performClick()
        assertEquals(Meal.Lunch, saved)
        compose.onNodeWithText("Add to Dinner").performScrollTo().performClick()
        assertEquals(Meal.Dinner, added)
    }
}
