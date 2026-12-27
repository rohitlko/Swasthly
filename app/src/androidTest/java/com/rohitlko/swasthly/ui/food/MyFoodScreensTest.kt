package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.rohitlko.swasthly.R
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

    private val hasVerticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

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

        // Without servings, the card shows the whole dish.
        compose.onNodeWithText("800 calories", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Servings").performScrollTo().performTextInput("3")
        compose.onNodeWithContentDescription("More: Servings").performClick()
        compose.runOnIdle { assertEquals("4", state.form.servings) }
        compose.onNodeWithText("200 calories", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Remove Ghee").performScrollTo().performClick()
        compose.onNodeWithText("175 calories", substring = true).performScrollTo().assertIsDisplayed()
        // Undo brings it back to its place, and keeps what was typed in the meantime.
        compose.onNodeWithText("Name").performScrollTo().performTextInput("Best ")
        compose.onNodeWithText("Undo").performClick()
        compose.runOnIdle {
            assertEquals(listOf(lentils, ghee), state.form.ingredients)
            assertTrue("Best" in state.form.name)
        }
        compose.onNodeWithText("Ghee").performScrollTo().performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { state.form.ingredients == listOf(lentils) }

        // Also while the undo message is there.
        compose.onNodeWithText("Ghee removed").assertIsDisplayed()
        compose.onNodeWithText("Type the numbers").performScrollTo()
        compose.onNode(hasVerticalScroll).performTouchInput { repeat(3) { swipeUp() } }
        compose.onNodeWithText("Delete").performClick()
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
        compose.onNodeWithText("Meals").performClick()
        compose.onNodeWithText("Usual lunch").performClick()
        compose.onNodeWithText("New saved meal").performClick()
        assertEquals(listOf("d1", null, "m1", null), opened)
    }

    @Test
    fun savingComesBackToTheFirstMistake() {
        var state by mutableStateOf(DishEditorState(form = DishForm(ingredients = List(8) { lentils.copy(name = "Lentils $it") })))
        compose.setContent {
            SwasthlyTheme {
                DishEditorContent(
                    state, { state = state.copy(form = it) }, {}, { _, _ -> },
                    { state = state.copy(errors = DishErrors(name = R.string.my_food_error_name, weight = R.string.dish_error_weight)) }, {}, {},
                )
            }
        }
        compose.onNodeWithText("Cooked weight, optional").performScrollTo()
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()
        compose.onNodeWithText("Enter a name").assertIsDisplayed()
        // The folded card opened, so its mistake can be seen too.
        compose.onNodeWithText("Cooked weight (g)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSavedMealShowsItsTotalAndCanLoseFoods() {
        var state by mutableStateOf(MealEditorState(isEditing = true, name = "Usual lunch", items = listOf(lentils, ghee)))
        var edited = -1
        compose.setContent {
            SwasthlyTheme {
                MealEditorContent(
                    state, {}, {}, { index, _ -> edited = index },
                    { gone -> state = state.copy(items = state.items.filterIndexed { i, _ -> i != gone }) },
                    { food, index -> state = state.copy(items = state.items.withRestored(food, index)) }, {}, {}, {},
                )
            }
        }
        compose.onNodeWithText("800 calories", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Ghee").performScrollTo().performClick()
        assertEquals(1, edited)
        compose.onNodeWithContentDescription("Remove Lentils").performScrollTo().performClick()
        compose.onNodeWithText("100 calories", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Undo").performClick()
        compose.runOnIdle { assertEquals(listOf(lentils, ghee), state.items) }
    }
}
