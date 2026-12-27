package com.rohitlko.swasthly.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.data.auth.LoginMethod
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(DeleteAccountState(LoginMethod.entries.toSet()))
    private var pressed = ""

    @Test
    fun deletingNeedsATickFirst() {
        compose.setContent {
            SwasthlyTheme {
                DeleteAccountContent(
                    state, { state = state.copy(understands = it) }, { state = state.copy(password = it) },
                    { pressed = "password" }, { pressed = "google" }, { pressed = "download" }, {},
                )
            }
        }
        compose.onNodeWithText("Download a copy first").performScrollTo().performClick()
        assertEquals("download", pressed)
        compose.onNodeWithText("Delete everything").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Continue with Google").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("I understand that everything will be deleted for good.").performScrollTo().performClick()
        compose.onNodeWithText("Delete everything").performScrollTo().assertIsEnabled().performClick()
        assertEquals("password", pressed)
        compose.onNodeWithText("Continue with Google").performScrollTo().performClick()
        assertEquals("google", pressed)
    }

    @Test
    fun consentCanBeRefused() {
        compose.setContent {
            SwasthlyTheme {
                ConsentScreen(true, { pressed = "agree $it" }, { pressed = "delete" }, { pressed = "log out" })
            }
        }
        compose.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        mapOf(
            "I agree to saving my health data" to "agree false", "Not now, log out" to "log out", "Delete account" to "delete",
        ).forEach { (text, result) ->
            compose.onNodeWithText(text).performScrollTo().performClick()
            assertEquals(result, pressed)
        }
        compose.onNodeWithText("Optional: also send", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("I agree to saving my health data").performScrollTo().performClick()
        assertEquals("agree true", pressed)
    }

    @Test
    fun dataCanBeDownloadedAndCrashReportsTurnedOn() {
        var privacy by mutableStateOf(PrivacyState(sendsCrashReports = false))
        compose.setContent {
            SwasthlyTheme {
                PrivacyContent(
                    privacy, { privacy = privacy.copy(sendsCrashReports = it) },
                    { privacy = privacy.copy(download = Download.Loading) }, { pressed = "delete" }, {},
                )
            }
        }
        compose.onNodeWithText("Send crash reports").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("What is sent?").performScrollTo().performClick()
        compose.onNodeWithText("Not added: your name, your email and your health data.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Delete account").performScrollTo().performClick()
        assertEquals("delete", pressed)
        compose.onNodeWithText("Download").performScrollTo().performClick()
        compose.onNodeWithText("Working on it…").assertIsNotEnabled()
        privacy = privacy.copy(download = Download.Saved)
        compose.onNodeWithText("Your data is saved.").performScrollTo().assertIsDisplayed()
        privacy = privacy.copy(download = Download.Failed)
        compose.onNodeWithText("Couldn't save your data", substring = true).performScrollTo().assertIsDisplayed()
    }
}
