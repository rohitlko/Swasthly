package com.rohitlko.swasthly.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate

/** Fills in the real form on a device, without touching Firebase. Needs the device set to US English. */
class ProfileFormScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val saved = mutableListOf<Profile>()
    private val repository = object : ProfileRepository {
        override fun observe(userId: String) = emptyFlow<ProfileStatus>()
        override suspend fun save(userId: String, profile: Profile): Boolean = saved.add(profile)
    }

    @Test
    fun fillingInTheFormSavesTheProfile() {
        val viewModel = ProfileFormViewModel(repository, Clock.systemDefaultZone())
        viewModel.onUnitsChange(Units.Metric)
        compose.setContent {
            SwasthlyTheme {
                ProfileFormScreen("1", viewModel, exitText = R.string.cancel, onExit = {})
            }
        }

        press("Next")
        compose.onNodeWithText("Choose one").performScrollTo().assertIsDisplayed()
        type("First name (optional)", "Asha")
        click("Choose your date of birth", first = true)
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput("05311990")
        compose.onNodeWithText("OK").performClick()
        click("Female")
        press("Next")

        type("Height (cm)", "165")
        type("Weight (kg)", "70")
        press("Next")

        click("Lose weight")
        type("Target (kg)", "62")
        click("0.25 kg")
        compose.onNodeWithText("calories a day").assertDoesNotExist()
        click("Lightly active")
        compose.onNodeWithText("calories a day").assertIsDisplayed()
        press("Save")
        compose.waitUntil(5_000) { saved.isNotEmpty() }

        with(saved.single()) {
            assertEquals("Asha", firstName)
            assertEquals(LocalDate.of(1990, 5, 31), birthDate)
            assertEquals(ActivityLevel.Light, activityLevel)
            assertEquals(Goal.Lose, goal)
            assertEquals(62.0, targetWeightKg!!, 0.0)
            assertEquals(0.25, weeklyPaceKg!!, 0.0)
        }
    }

    @Test
    fun oneTapStartsAtAUsualHeight() {
        val viewModel = ProfileFormViewModel(repository, Clock.systemDefaultZone())
        viewModel.onUnitsChange(Units.Metric)
        compose.setContent { SwasthlyTheme { ProfileFormScreen("1", viewModel, exitText = R.string.cancel, onExit = {}) } }
        type("First name (optional)", "Asha")
        compose.runOnIdle {
            viewModel.onBirthDateChange(LocalDate.of(1990, 5, 31))
            viewModel.onSexChange(com.rohitlko.swasthly.data.profile.Sex.Female)
        }
        press("Next")
        val more = compose.onNodeWithContentDescription("More: Height (cm)")
        more.performClick()
        assertEquals("170", viewModel.state.heightCm)
        more.performClick()
        assertEquals("171", viewModel.state.heightCm)
    }

    /** The button at the bottom, which doesn't scroll. */
    private fun press(text: String) = compose.onNodeWithText(text).performClick()

    private fun click(text: String, first: Boolean = false) {
        val node = if (first) {
            compose.onAllNodesWithText(text)[0]
        } else {
            compose.onNodeWithText(text)
        }
        node.performScrollTo().performClick()
    }

    private fun type(label: String, text: String) =
        compose.onNodeWithText(label).performScrollTo().performTextInput(text)
}
