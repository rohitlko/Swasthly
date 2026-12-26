package com.rohitlko.swasthly.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
                    { pressed = "password" }, { pressed = "google" }, {},
                )
            }
        }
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
                ConsentScreen(true, { pressed = "agree" }, { pressed = "delete" }, { pressed = "log out" })
            }
        }
        compose.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        mapOf(
            "I agree to saving my health data" to "agree", "Not now, log out" to "log out", "Delete account" to "delete",
        ).forEach { (text, result) ->
            compose.onNodeWithText(text).performScrollTo().performClick()
            assertEquals(result, pressed)
        }
    }
}
