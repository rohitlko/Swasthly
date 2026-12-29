package com.rohitlko.swasthly.ui.progress

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.centerRight
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipe
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import com.rohitlko.swasthly.ui.weight.WeightCalendarContent
import com.rohitlko.swasthly.ui.weight.WeightCalendarState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class ProgressScreenTest {

    @get:Rule
    val compose = createComposeRule()

    /** A Sunday. */
    private val today = LocalDate.of(2026, 12, 27)
    private val profile = Profile(
        "Asha", LocalDate.of(1990, 5, 31), Sex.Female, 165.0, 70.0, ActivityLevel.Light, Goal.Lose, 62.0, 0.5,
        Units.Metric,
    )
    private var range: ProgressRange? = null
    private val moves = mutableListOf<String>()
    private val links = ProgressLinks({ moves += "weight" }, { moves += "food" }, { moves += "gym" }, { moves += "water" }, { moves += "habits" }, { moves += "steps" })

    private fun food(daysAgo: Long, calories: Double) = FoodEntry(
        "$daysAgo", today.minusDays(daysAgo), Meal.Lunch, "usda:1", "Dal", null, 1.0, 1.0,
        Nutrients(calories, 50.0, 200.0, 40.0), 1,
    )

    private fun show(state: ProgressState) = compose.setContent {
        SwasthlyTheme { ProgressContent(state, profile, { range = it }, { moves += "back" }, { moves += "next" }, {}, links, {}) }
    }

    @Test
    fun chartsExplainThemselvesAndAnswerTaps() {
        show(
            ProgressState(
                ProgressPeriod(today),
                weights = Load.Ready((0L..6L).map { WeightEntry(today.minusDays(it), 69.0 + it * 0.2) }),
                food = Load.Ready(listOf(food(0, 300.0), food(1, 1_400.0), food(2, 1_600.0), food(8, 1_350.0))),
                workouts = Load.Ready(emptyList()),
                water = Load.Ready(WaterRecord(mapOf(today.minusDays(1) to 3_000, today.minusDays(2) to 500), 2_000)),
                habits = Load.Ready(
                    listOf(Habit("1", "Walk", DayOfWeek.entries.toSet(), setOf(today.minusDays(1)), today.minusDays(2))),
                ),
            ),
        )
        compose.onNodeWithText("Next").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next").assertIsNotEnabled()
        compose.onNodeWithText("Something logged on 7 of 7 days").assertIsDisplayed()
        compose.onNodeWithText("−0.6 kg").assertIsDisplayed()
        compose.onNodeWithText("Trend: 0.6 kg less").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Average 1,500 calories a day").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("150 calories more than last week").performScrollTo().assertIsDisplayed()
        val chart = compose.onNodeWithContentDescription("Average 1,500 calories a day", substring = true)
        chart.performScrollTo()
        // The last bar is today.
        chart.performTouchInput { click(centerRight.copy(x = right - 5f)) }
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "300 calories\nSun, 27 Dec"))
        chart.performTouchInput {
            swipe(centerRight.copy(x = right - 5f), centerRight.copy(x = right - width * 0.2f), 300)
        }
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1,400 calories\nSat, 26 Dec"))
        compose.onNodeWithText("Goal reached on 1 of 2 logged days").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No workouts in this period.").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Walk") and hasText("Done on 1 of 2 planned days")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Streak 1 · best 1", substring = true).assertExists()
        compose.onNodeWithText("Water").performScrollTo().performClick()
        assertEquals(listOf("water"), moves)
        compose.onNodeWithText("3 months").performScrollTo().performClick()
        assertEquals(ProgressRange.ThreeMonths, range)
    }

    @Test
    fun swipingTheOverviewGoesThroughTimeButNotIntoTheFuture() {
        var state by mutableStateOf(ProgressState(ProgressPeriod(today)))
        compose.setContent {
            SwasthlyTheme { ProgressContent(state, profile, {}, { moves += "back" }, { moves += "next" }, {}, links, {}) }
        }
        val card = compose.onNodeWithText("weight trend", useUnmergedTree = true)
        card.performTouchInput { swipe(center, center.copy(x = center.x - 500f), 200) }
        assertEquals(emptyList<String>(), moves)
        card.performTouchInput { swipe(center, center.copy(x = center.x + 500f), 200) }
        assertEquals(listOf("back"), moves)
        compose.runOnIdle { state = ProgressState(ProgressPeriod(today, back = 1)) }
        card.performTouchInput { swipe(center, center.copy(x = center.x - 500f), 200) }
        assertEquals(listOf("back", "next"), moves)
    }

    @Test
    fun stepsShowUpOnceConnected() {
        var state by mutableStateOf(ProgressState(ProgressPeriod(today)))
        compose.setContent { SwasthlyTheme { ProgressContent(state, profile, {}, {}, {}, {}, links, {}) } }
        compose.onNodeWithText("Steps").assertDoesNotExist()
        val days = mapOf(today to 700, today.minusDays(1) to 8_200, today.minusDays(3) to 5_800, today.minusDays(8) to 4_000)
        state = state.copy(steps = Load.Ready(StepsHistory(days, 8_000, today.minusDays(29))))
        compose.onNodeWithText("Goal reached on 1 of 2 days").performScrollTo().assertIsDisplayed()
        // Nobody knows whether counting had started a week earlier.
        compose.onNodeWithText("steps more than", substring = true).assertDoesNotExist()
        val more = days + (today.minusDays(15) to 100)
        state = state.copy(steps = Load.Ready(StepsHistory(more, 8_000, today.minusDays(29))))
        compose.onNodeWithText("3,000 steps more than last week").performScrollTo().assertIsDisplayed()
        state = state.copy(steps = Load.Ready(StepsHistory(emptyMap(), 8_000, today.minusDays(1))))
        compose.onNodeWithText("No steps counted in this period.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Health Connect shares your steps from", substring = true).assertExists()
        compose.onNodeWithText("Steps").performScrollTo().performClick()
        assertEquals(listOf("steps"), moves)
    }

    @Test
    fun emptyAndFailedCardsSaySo() {
        show(ProgressState(ProgressPeriod(today), Load.Failed, Load.Ready(emptyList()), Load.Loading))
        compose.onNodeWithText("Couldn't load this right now. Please try again later.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Calories eaten").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theCalendarShowsAndCorrectsEachDay() {
        var saved: Pair<LocalDate, Double>? = null
        var range: ProgressRange? = null
        var opened = ""
        compose.setContent {
            SwasthlyTheme {
                WeightCalendarContent(
                    WeightCalendarState(
                        today, YearMonth.from(today), false,
                        mapOf(today.minusDays(1) to 69.4, today.minusDays(5) to 70.0),
                    ),
                    profile, {}, {}, { range = it }, { day, kg -> saved = day to kg }, {}, { opened = "reminders" }, {}, {},
                )
            }
        }
        compose.onNodeWithContentDescription("Saturday, 26 December: 69.4 kg, less than before").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Monday, 28 December: no weight").assertIsNotEnabled()
        for (text in listOf("2 weigh-ins this month", "69.7 kg", "−0.6 kg", "69.4 kg", "70 kg")) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("3 months").performScrollTo().performClick()
        assertEquals(ProgressRange.ThreeMonths, range)
        compose.onNodeWithContentDescription("Daily reminder").performClick()
        assertEquals("reminders", opened)
        compose.onNodeWithContentDescription("Friday, 25 December: no weight").performScrollTo().performClick()
        compose.onNodeWithText("Weight on Fri, 25 Dec").assertIsDisplayed()
        compose.onNodeWithText("70").performTextReplacement("69.6")
        compose.onNodeWithText("Save").performClick()
        assertEquals(today.minusDays(2) to 69.6, saved)
    }
}
