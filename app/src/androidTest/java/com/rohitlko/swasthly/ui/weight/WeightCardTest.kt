package com.rohitlko.swasthly.ui.weight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WeightCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 26)
    private val profile = Profile(
        "Asha", LocalDate.of(1990, 5, 31), Sex.Female, 165.0, 70.0, ActivityLevel.Light, Goal.Lose, 62.0, 0.5,
        Units.Metric,
    )
    private var saved: Double? = null
    private var removed = false

    private fun show(profile: Profile, vararg entries: WeightEntry) = compose.setContent {
        SwasthlyTheme {
            WeightCalendarContent(
                WeightCalendarState(
                    today, YearMonth.from(today), isLoading = false, weights = emptyMap(),
                    newest = WeightState(today, isLoading = false, entries.toList()), first = entries.lastOrNull(),
                ),
                profile, {}, {}, {}, { _, kg -> saved = kg }, { removed = true }, {}, {}, {},
            )
        }
    }

    @Test
    fun firstWeighInStartsFromTheProfile() {
        show(profile)
        compose.onNodeWithText("Add today's weight").performClick()
        compose.onNodeWithContentDescription("Less: kg").performClick()
        compose.onNodeWithText("Save").performClick()
        assertEquals(69.9, saved!!, 0.001)
    }

    @Test
    fun showsTheChangeAndRefusesImpossibleNumbers() {
        show(profile, WeightEntry(today, 69.4), WeightEntry(today.minusDays(1), 69.8))
        compose.onNodeWithText("69.4 kg").assertIsDisplayed()
        compose.onNodeWithText("0.4 kg less than on Fri, 25 Dec").assertIsDisplayed()
        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithText("69.4").performTextReplacement("7")
        compose.onNodeWithText("Save").performClick()
        assertEquals(null, saved)
        compose.onNodeWithText("7").performTextReplacement("69,2")
        compose.onNodeWithText("Save").performClick()
        assertEquals(69.2, saved!!, 0.001)
        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithText("Remove this weight").performScrollTo()
        compose.onNodeWithText("Remove this weight").performClick()
        assertEquals(true, removed)
    }

    @Test
    fun reachingTheTargetSuggestsANewGoal() {
        show(profile.copy(units = Units.Imperial), WeightEntry(today.minusDays(2), 61.9))
        // The only weigh-in is also where the way starts.
        compose.onAllNodesWithText("136.5 lb").assertCountEquals(2)[0].assertIsDisplayed()
        compose.onNodeWithText("Last weighed on Thu, 24 Dec").assertIsDisplayed()
        compose.onNodeWithText("You've reached your target weight", substring = true).assertIsDisplayed()
    }

    @Test
    fun theRulerChangesTheNumber() {
        show(profile, WeightEntry(today.minusDays(1), 70.0))
        compose.onNodeWithText("Add today's weight").performClick()
        // Pulling the ruler to the left moves on to higher numbers.
        compose.onNodeWithContentDescription("Ruler").performTouchInput { swipeLeft(centerX, centerX - 200f, 600) }
        compose.onNodeWithText("Save").performClick()
        assertTrue("$saved", saved!! in 70.3..80.0)
        // In whole tenths.
        assertEquals(Math.round(saved!! * 10) / 10.0, saved!!, 1e-9)
    }
}
