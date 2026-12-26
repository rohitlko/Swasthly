package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Needs the device set to US English. */
class MyFoodScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val lentils = FoodAmount("usda:1", "Lentils", null, 200.0, 200.0, Nutrients(700.0, 48.0, 120.0, 2.0))
    private val ghee = FoodAmount("usda:2", "Ghee", "1 tablespoon", 1.0, 13.0, Nutrients(100.0, 0.0, 0.0, 12.0))
    private val dish = Dish("d1", "My dal", listOf(lentils), 4.0, null, Nutrients(800.0, 48.0, 120.0, 14.0), 1)
    private val meal = SavedMeal("m1", "Usual lunch", listOf(lentils, ghee), 1)

    @Test
    fun dishShowsOneServingAndCanSwitchToTypedNumbers() {
        var state by mutableStateOf(
            DishEditorState(isEditing = true, form = DishForm("My dal", ingredients = listOf(lentils, ghee))),
        )
        var deleted = false
        compose.setContent {
            SwasthlyTheme {
                DishEditorContent(state, { state = state.copy(form = it) }, {}, { _, _ -> }, {}, { deleted = true }, {})
            }
        }
        compose.onNodeWithContentDescription("Picture of this dish").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Biryani")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Biryani").performClick()
        compose.runOnIdle { assertEquals("biryani", state.form.picture) }
        compose.onNodeWithContentDescription("Picture of this dish").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("🍲"))
        compose.onNodeWithText("🍲").performClick()
        compose.runOnIdle { assertEquals("🍲", state.form.picture) }
        compose.onNodeWithContentDescription("Picture of this dish").performClick()
        compose.onNodeWithText("Pick by name").performClick()
        compose.runOnIdle { assertEquals(null, state.form.picture) }

        compose.onNodeWithText("How many servings does it make?").performScrollTo().performTextInput("4")
        compose.onNodeWithText("200 calories").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Remove Ghee").performScrollTo().performClick()
        compose.onNodeWithText("175 calories").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Delete").performScrollTo().performClick()
        compose.onNodeWithText("Yes, delete").performClick()
        assertTrue(deleted)

        compose.onNodeWithText("Type the numbers").performScrollTo().performClick()
        compose.onNodeWithText("Calories").performScrollTo().performTextInput("650")
        assertEquals("650", state.form.calories)
    }

    @Test
    fun searchShowsMyFood() {
        var added = ""
        var chosen = ""
        val state = FoodSearchState(
            meals = listOf(meal),
            dishes = listOf(FoodChoice(dish.key, dish.name, 200.0, isDish = true)),
        )
        compose.setContent {
            SwasthlyTheme { FoodSearchContent(state, {}, {}, { chosen = it }, {}, { added = it.id }, {}, {}, {}, {}, {}, null) }
        }
        compose.onNodeWithText("Saved meals").performClick()
        compose.onNodeWithContentDescription("Add Usual lunch").performClick()
        assertEquals("m1", added)
        compose.onNodeWithText("My dishes").performClick()
        compose.onNodeWithText("200 calories per serving").performClick()
        assertEquals("dish:d1", chosen)
    }

    @Test
    fun myFoodOpensDishesAndMeals() {
        val opened = mutableListOf<String?>()
        compose.setContent {
            SwasthlyTheme {
                MyFoodContent(MyFoodState(false, listOf(dish), listOf(meal)), { opened += it }, { opened += it }, {})
            }
        }
        compose.onNodeWithText("My dal").performClick()
        compose.onNodeWithText("New dish").performClick()
        compose.onNodeWithText("Usual lunch").performScrollTo().performClick()
        assertEquals(listOf("d1", null, "m1"), opened)
    }
}
