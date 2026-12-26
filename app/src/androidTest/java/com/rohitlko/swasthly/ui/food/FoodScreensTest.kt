package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.data.food.Food
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.data.food.PhotoCredit
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.domain.EatenFood
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.ShownDay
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
            FoodAmountState(
                food = dal, meal = Meal.Lunch, portion = dal.portions[0], quantity = "1",
                day = today, days = FoodDays(mapOf(today to emptyList()), addsBurnt = false),
            ),
        )
        compose.setContent {
            SwasthlyTheme {
                FoodAmountContent(
                    state = state,
                    target = 1_900,
                    onPortionChange = { state = state.copy(portion = it, quantity = "100") },
                    onQuantityChange = { state = state.copy(quantity = it) },
                    onStep = { state = state.copy(quantity = state.stepped(it)!!) },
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
        compose.onNodeWithText("After this: 1,552 left").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Less").performScrollTo().performClick().assertIsNotEnabled()
        compose.onNodeWithText("174 calories").performScrollTo().assertIsDisplayed()
        repeat(2) { compose.onNodeWithContentDescription("More").performScrollTo().performClick() }
        compose.onNodeWithText("1.5").assertExists()
        compose.onNodeWithText("522 calories").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("31 g", substring = true).assertExists()
        compose.onNodeWithText("Weigh it in grams").performScrollTo().performClick()
        compose.onNodeWithText("145 calories").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dinner").performScrollTo().performClick()
        assertEquals(Meal.Dinner, state.meal)
    }

    @Test
    fun photoCreditsNameThePhotographerAndTheLicense() {
        val credit = PhotoCredit("dal", "Dal", "Asha", "CC BY 3.0", "https://creativecommons.org/licenses/by/3.0", "https://example.com")
        compose.setContent { SwasthlyTheme { PhotoCreditsContent(listOf(credit), {}) } }
        listOf("Dal", "Photo: Asha", "Source", "CC BY 3.0").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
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
                    onMealChange = { state = state.copy(meal = it) },
                    onChoose = { chosen = it },
                    onQuickAdd = {},
                    onUndo = {},
                    onUndoOver = {},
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
    fun recentFoodIsAddedAgainInOneTap() {
        val last = entry("e1", today, Meal.Lunch, 522.0)
        val choice = FoodChoice("usda:1", "Dal", 145.0, last = last.toAmount())
        var state by mutableStateOf(FoodSearchState(day = today.minusDays(1), today = today, meal = Meal.Lunch, recent = listOf(choice)))
        var isDone = false
        compose.setContent {
            SwasthlyTheme {
                FoodSearchContent(
                    state = state,
                    onQueryChange = { state = state.copy(query = it) },
                    onMealChange = { state = state.copy(meal = it) },
                    onChoose = {},
                    onQuickAdd = {
                        state = state.copy(dayFoods = listOf(last.copy(meal = state.meal)), added = AddedFood(it.key, it.name, listOf("e1")))
                    },
                    onAddMeal = {},
                    onUndo = { state = state.copy(dayFoods = emptyList(), added = null) },
                    onUndoOver = {},
                    onOpenMyFood = {},
                    onBack = { isDone = true },
                    onScan = {},
                    scanError = null,
                )
            }
        }
        compose.onNodeWithText("Yesterday").assertIsDisplayed()
        compose.onNodeWithText("1.5 × 1 cup · 522 calories").assertIsDisplayed()
        compose.onNodeWithText("Done").assertDoesNotExist()
        compose.onNodeWithText("Dinner").performClick()
        compose.onNodeWithContentDescription("Add Dal").performClick()
        compose.onNodeWithContentDescription("Dal added").assertIsDisplayed()
        compose.onNodeWithText("1 food · 522 calories").assertIsDisplayed()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Done").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add Dal").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle { assertEquals(true, isDone) }

        compose.onNodeWithText("Saved meals").performClick()
        compose.onNodeWithText("Save foods you often eat together", substring = true).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("da")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Recent").assertIsDisplayed()
    }

    @Test
    fun nutritionShowsWhereItCameFromAndWhatIsMissing() {
        fun food(name: String, vararg more: Pair<Nutrient, Double>) =
            EatenFood("usda:$name", name, Nutrients(300.0, 10.0, 40.0, 5.0, mapOf(*more)))
        val loaded = LoadedNutrition(today, today, listOf(food("Dal", Nutrient.Iron to 6.0, Nutrient.Salt to 1.25), food("Whey")), 1)
        var state by mutableStateOf(NutritionState(ShownDay(today), loaded = loaded))
        compose.setContent {
            SwasthlyTheme { NutritionContent(state, {}, { state = state.copy(isWeek = it, loaded = loaded.copy(foods = emptyList())) }, {}) }
        }
        compose.onNodeWithText("600 calories").assertIsDisplayed()
        compose.onNodeWithText("6+ of 14 mg").performScrollTo().performClick()
        compose.onNodeWithText("1 of 2 foods has no value for this.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dal").assertExists()
        compose.onNodeWithText("Iron").performScrollTo().performTouchInput { click(Offset(centerX, 12.dp.toPx())) }
        compose.onNodeWithText("Dal").assertDoesNotExist()
        compose.onNodeWithText("1.3+ of 6 g").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("7-day average").performScrollTo().performClick()
        compose.onNodeWithText("No food was logged in these seven days.").assertIsDisplayed()
    }

    private fun entry(id: String, day: LocalDate, meal: Meal, calories: Double) =
        FoodEntry(id, day, meal, "usda:1", "Dal $id", "1 cup", 1.5, 360.0, Nutrients(calories, 25.0, 30.0, 20.0), 1)

    @Test
    fun diaryShowsADayAndDeletesWithUndo() {
        val lunch = entry("e1", today, Meal.Lunch, 522.0)
        val dinner = entry("e2", today.minusDays(1), Meal.Dinner, 700.0)
        val week = (0L..13L).associate { today.minusDays(it) to emptyList<FoodEntry>() }
        var state by mutableStateOf(
            FoodDayState(
                ShownDay(today),
                days = FoodDays(week + (today to listOf(lunch)) + (today.minusDays(1) to listOf(dinner)), addsBurnt = false),
            ),
        )
        fun put(day: LocalDate, foods: List<FoodEntry>, deleted: FoodEntry?) {
            state = state.copy(days = state.days.copy(foods = state.days.foods + (day to foods)), deleted = deleted)
        }
        val asked = mutableListOf<String>()
        var nutritionOpened = 0
        compose.setContent {
            SwasthlyTheme {
                FoodDiaryContent(
                    state = state,
                    target = 500,
                    onChoose = { state = state.copy(shown = state.shown.choose(it)) },
                    onMoveMonth = {},
                    onOpenCalendar = { state = state.copy(isCalendarOpen = it) },
                    onAddFood = { asked += "add $it" },
                    onCopy = { asked += "copy $it" },
                    onEdit = { asked += "edit ${it.id}" },
                    onDelete = { put(today, emptyList(), it) },
                    onUndo = { put(today, listOf(lunch), null) },
                    onUndoOver = {},
                    onSaveMeal = { asked += "save $it" },
                    onOpenMyFood = {},
                    onOpenNutrition = { nutritionOpened++ },
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("All nutrients").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, nutritionOpened) }
        compose.onNodeWithText("522 calories, 22 over").assertIsDisplayed()
        compose.onNodeWithText("Target: 500 calories").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next day").assertIsNotEnabled()
        compose.onNodeWithText("1.5 × 1 cup").performScrollTo().performClick()
        compose.onNodeWithText("Save as meal").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Add to Dinner").performScrollTo().performClick()
        compose.onNodeWithText("Copy from yesterday (700 calories)").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("edit e1", "save Lunch", "add Dinner", "copy Dinner"), asked) }

        // Folds up and opens again.
        compose.onNodeWithText("Lunch").performScrollTo().performClick()
        compose.onNodeWithText("Dal e1").assertDoesNotExist()
        compose.onNodeWithText("Lunch").performClick()

        compose.onNodeWithText("Dal e1").performScrollTo().performTouchInput { swipeLeft() }
        compose.onNodeWithText("Dal e1 deleted").assertIsDisplayed()
        compose.onNodeWithText("Dal e1").assertDoesNotExist()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Dal e1").performScrollTo().assertIsDisplayed()

        compose.onNodeWithContentDescription("Yesterday: 700 calories").performScrollTo().performClick()
        compose.onNodeWithText("700 calories, 200 over").assertIsDisplayed()
        compose.onNodeWithText("Dal e2").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dal e1").assertDoesNotExist()
    }
}
