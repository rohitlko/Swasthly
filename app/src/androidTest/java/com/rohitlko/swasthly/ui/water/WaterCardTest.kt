package com.rohitlko.swasthly.ui.water

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Rule
import org.junit.Test

/** Needs the device set to US English. */
class WaterCardTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(WaterState(isLoading = false, totalMl = 0))

    private fun show(units: Units) = compose.setContent {
        SwasthlyTheme {
            WaterCard(
                state = state,
                suggestedGoalMl = 2_500,
                units = units,
                onAdd = { state = state.copy(totalMl = state.totalMl!! + it, canUndo = true) },
                onUndo = { state = state.copy(totalMl = 0, canUndo = false) },
                onGoalChange = { state = state.copy(customGoalMl = it) },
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
    }

    @Test
    fun usesFluidOunces() {
        show(Units.Imperial)
        click("+8 fl oz")
        click("+16 fl oz")
        sees("24 of 85 fl oz")
    }
}
