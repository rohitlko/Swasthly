package com.rohitlko.swasthly.ui.water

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
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Needs the device set to US English. */
class WaterCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private var opened = 0
    private var state by mutableStateOf(WaterState(ShownDay(today), isLoading = false, totalMl = 0))

    private fun show(units: Units) = compose.setContent {
        SwasthlyTheme {
            WaterCard(
                state = state,
                suggestedGoalMl = 2_500,
                units = units,
                onAdd = { state = state.copy(totalMl = state.totalMl!! + it, canUndo = true) },
                onUndo = { state = state.copy(totalMl = 0, canUndo = false) },
                onGoalChange = { state = state.copy(customGoalMl = it) },
                onOpen = { opened++ },
            )
        }
    }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()
    private fun sees(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    @Test
    fun addsDrinksAndChangesTheGoal() {
        show(Units.Metric)
        compose.onNodeWithText("Undo").assertIsNotEnabled()
        click("+250 ml")
        click("+500 ml")
        sees("750 of 2,500 ml")

        click("Other amount")
        compose.onNode(hasSetTextAction()).performTextInput("5000")
        click("Add")
        sees("Enter an amount between 1 ml and 2,000 ml")
        compose.onNode(hasSetTextAction()).performTextReplacement("330")
        click("Add")
        sees("1,080 of 2,500 ml")

        click("Change goal")
        compose.onNode(hasSetTextAction()).performTextReplacement("1000")
        click("Save")
        sees("1,080 of 1,000 ml")
        sees("You've reached your goal for today.")

        click("Change goal")
        click("Use suggested: 2,500 ml")
        sees("1,080 of 2,500 ml")
        click("Undo")
        sees("0 of 2,500 ml")
        compose.runOnIdle { assertEquals(0, opened) }
        // The card is one element: tap its title, because the middle is a button of its own.
        compose.onNodeWithText("Water today").performTouchInput { click(Offset(centerX, 24.dp.toPx())) }
        compose.runOnIdle { assertEquals(1, opened) }
        sees("0 of 2,500 ml")
    }

    @Test
    fun anOlderDayCanBeCorrected() {
        val month = WaterDays(isLoading = false, totals = mapOf(today.minusDays(3) to 1_000, today.minusDays(4) to 2_000))
        compose.setContent {
            SwasthlyTheme {
                WaterContent(
                    state = state, month = month, week = month, suggestedGoalMl = 2_500, units = Units.Metric,
                    onChoose = { state = state.copy(shown = state.shown.choose(it), totalMl = month.totals[it] ?: 0) },
                    onMoveMonth = {}, onAdd = {}, onUndo = {}, onGoalChange = {}, onBack = {},
                    onTotalChange = { state = state.copy(totalMl = it) },
                )
            }
        }
        compose.onNodeWithContentDescription("Show calendar").performClick()
        sees("Average 1,500 ml on 2 days with water")
        compose.onNodeWithContentDescription("Tuesday, 22 December: 1,000 ml").performClick()
        sees("Tue, 22 December")
        // The rings below the glass go to a day too.
        compose.onNodeWithContentDescription("Mon, 21 December: 2,000 ml").performScrollTo().performClick()
        sees("Mon, 21 December")
        compose.onNodeWithText("2,000 of 2,500 ml").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Next day").performClick()
        sees("Tue, 22 December")
        compose.onNodeWithText("Correct total").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("2600")
        click("Save")
        compose.onNodeWithText("2,600 of 2,500 ml").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Goal reached").assertExists()
    }

    @Test
    fun usesFluidOunces() {
        show(Units.Imperial)
        click("+8 fl oz")
        click("+16 fl oz")
        sees("24 of 85 fl oz")
    }
}
