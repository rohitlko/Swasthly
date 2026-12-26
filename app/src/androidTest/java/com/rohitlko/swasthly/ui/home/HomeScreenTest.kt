package com.rohitlko.swasthly.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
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

    private var settings by mutableStateOf(CalorieSettingsState(isLoading = false, addsBurnt = false))
    private var opened = ""

    private fun show(profile: Profile, eaten: Int = 860) = compose.setContent {
        val plan = calculateCaloriePlan(profile, LocalDate.now())
        SwasthlyTheme {
            HomeScreen(
                email = "asha@example.com",
                profile = profile,
                onEditProfile = { opened = "profile" },
                onOpenReminders = { opened = "reminders" },
                onOpenProgress = { opened = "progress" },
                onOpenPrivacy = { opened = "privacy" },
                onDeleteAccount = { opened = "delete" },
                onLogOut = { opened = "log out" },
            ) {
                CaloriesCard(
                    today = TodayCalories(
                        calories = CaloriesLeft(plan.target, eaten, 150, settings.addsBurnt == true),
                        eaten = Nutrients(eaten.toDouble(), 41.0, 102.0, 33.0),
                    ),
                    plan = plan,
                    profile = profile,
                    settings = settings,
                    onAddsBurntChange = { settings = settings.copy(addsBurnt = it) },
                    onAddFood = { opened = "food" },
                    onOpenGym = { opened = "gym" },
                )
            }
        }
    }

    @Test
    fun showsWhatIsLeftAndExplainsTheTarget() {
        show(profile)
        listOf("500", "calories left", "1,360", "860", "150", "41 g", "102 g", "33 g").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("How is this worked out?").performScrollTo().performClick()
        listOf("1,390", "1,910", "-550", "not medical advice").forEach {
            compose.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("-550").assertDoesNotExist()
    }

    @Test
    fun burntCaloriesCanBeAddedBack() {
        show(profile)
        compose.onNodeWithText("Burnt calories: not added").performScrollTo().performClick()
        compose.onNodeWithText("already includes regular activity", substring = true).assertExists()
        compose.onNodeWithText("Add burnt calories back").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Burnt calories: added back").assertExists()
        compose.onNodeWithText("650").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun eatingMoreIsShownCalmly() {
        show(profile, eaten = 1_500)
        compose.onNodeWithText("140").assertIsDisplayed()
        compose.onNodeWithText("over your target").assertIsDisplayed()
    }

    @Test
    fun explainsTheSafeMinimum() {
        show(profile.copy(weeklyPaceKg = 0.75, units = Units.Imperial))
        compose.onNodeWithText("1,200").assertIsDisplayed()
        compose.onNodeWithText(
            "We don't suggest less than 1,200 calories a day, so expect to lose about 1.3 lb a week.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun profileAndLogOutAreBehindTheAccountButton() {
        show(profile)
        compose.onNodeWithText("Workout").performScrollTo().performClick()
        assertEquals("gym", opened)
        compose.onNodeWithText("Progress").performClick()
        assertEquals("progress", opened)
        compose.onNodeWithContentDescription("Profile and account").performClick()
        compose.onNodeWithText("asha@example.com").assertIsDisplayed()
        compose.onNodeWithText("Log out").performClick()
        assertEquals("log out", opened)
        compose.onNodeWithText("Edit profile").performClick()
        assertEquals("profile", opened)
        compose.onNodeWithContentDescription("Profile and account").performClick()
        compose.onNodeWithText("Privacy and data").performScrollTo().performClick()
        assertEquals("privacy", opened)
    }
}
