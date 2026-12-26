package com.rohitlko.swasthly.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Needs the device set to US English. */
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val profile = Profile(
        firstName = "Asha",
        birthDate = LocalDate.now().minusYears(36),
        sex = Sex.Female,
        heightCm = 165.0,
        weightKg = 70.0,
        activityLevel = ActivityLevel.Light,
        goal = Goal.Lose,
        targetWeightKg = 62.0,
        weeklyPaceKg = 0.5,
        units = Units.Metric,
    )

    private fun show(profile: Profile) = compose.setContent {
        SwasthlyTheme { HomeScreen("asha@example.com", profile, onEditProfile = {}, onLogOut = {}) }
    }

    @Test
    fun showsTheTargetAndExplainsIt() {
        show(profile)
        compose.onNodeWithText("1,360").assertIsDisplayed()

        compose.onNodeWithText("How is this worked out?").performClick()
        listOf("1,390", "1,910", "-550", "not medical advice").forEach {
            compose.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("-550").assertDoesNotExist()
    }

    @Test
    fun explainsTheSafeMinimum() {
        show(profile.copy(weeklyPaceKg = 0.75, units = Units.Imperial))
        compose.onNodeWithText("1,200").assertIsDisplayed()
        compose.onNodeWithText(
            "We don't suggest less than 1,200 calories a day, so expect to lose about 1.3 lb a week.",
        ).assertIsDisplayed()
    }
}
