package com.rohitlko.swasthly.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AuthScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(AuthFormState())
    private var pressed = ""

    @Test
    fun logInHasEverythingAndShowsProblems() {
        compose.setContent {
            SwasthlyTheme {
                LoginContent(
                    state, { state = state.copy(email = it) }, { state = state.copy(password = it) }, { pressed = "log in" },
                    { pressed = "google" }, { pressed = "sign up" }, { pressed = "forgot" },
                )
            }
        }
        compose.onNodeWithText("Email").performTextInput("asha@example.com")
        compose.onNodeWithText("Password").performTextInput("secret12")
        assertEquals("asha@example.com" to "secret12", state.email to state.password)
        // Hidden until the eye is tapped.
        fun shown() = compose.onNodeWithText("Password").fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertEquals("•".repeat(8), shown())
        compose.onNodeWithContentDescription("Show password").performClick()
        assertEquals("secret12", shown())
        compose.onNodeWithContentDescription("Hide password").performClick()
        for ((text, result) in listOf(
            "Forgot password?" to "forgot", "Log in" to "log in", "Continue with Google" to "google", "New here? Create an account" to "sign up",
        )) {
            compose.onNodeWithText(text).performScrollTo().performClick()
            assertEquals(result, pressed)
        }
        state = state.copy(emailError = R.string.error_email_invalid, formError = R.string.error_wrong_credentials)
        compose.onNodeWithText("Enter a valid email address", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Wrong email or password").performScrollTo().assertIsDisplayed()
        state = AuthFormState(isLoading = true)
        compose.onNodeWithText("Continue with Google").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun signUpTicksTheRulesThatAreMet() {
        compose.setContent {
            SwasthlyTheme {
                SignUpContent(
                    state, {}, { state = state.copy(password = it) }, { state = state.copy(confirmPassword = it) }, { pressed = "sign up" }, {}, {},
                )
            }
        }
        fun rule(name: String) = compose.onNodeWithContentDescription(name, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule("At least 8 characters")
        rule("Both passwords match")
        compose.onNodeWithText("Password").performScrollTo().performTextInput("secret12")
        rule("At least 8 characters: done")
        rule("Both passwords match")
        compose.onNodeWithText("Confirm password").performScrollTo().performTextInput("secret12")
        rule("Both passwords match: done")
        compose.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sign up").performScrollTo().performClick()
        assertEquals("sign up", pressed)
    }

    @Test
    fun theEmailCanBeSentAgainAfterAWait() {
        var verify by mutableStateOf(VerifyEmailState(resendInSeconds = 12))
        compose.setContent {
            SwasthlyTheme {
                VerifyEmailContent(verify, "asha@example.com", { pressed = "check" }, { pressed = "resend" }, { pressed = "delete" }, { pressed = "log out" })
            }
        }
        compose.onNodeWithText("asha@example.com", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Resend email in 12 s").performScrollTo().assertIsNotEnabled()
        verify = VerifyEmailState()
        compose.onNodeWithText("Resend email").performScrollTo().assertIsEnabled()
        for ((text, result) in listOf("Resend email" to "resend", "I've verified" to "check", "Log out" to "log out", "Delete account" to "delete")) {
            compose.onNodeWithText(text).performScrollTo().performClick()
            assertEquals(result, pressed)
        }
    }

    @Test
    fun theTickAfterConfirmingEndsByItself() {
        var isDone = false
        compose.setContent { SwasthlyTheme { EmailConfirmedScreen { isDone = true } } }
        compose.waitUntil(5_000) { isDone }
        assertTrue(isDone)
    }
}
