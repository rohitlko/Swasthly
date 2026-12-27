package com.rohitlko.swasthly.ui.reminders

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
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class RemindersScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(ReminderSettings())
    private var openedSettings = false
    private val now = LocalDateTime.of(2026, 12, 27, 11, 45)

    private fun show(canNotify: Boolean) = compose.setContent {
        SwasthlyTheme { RemindersContent(settings, now, canNotify, { settings = it }, { openedSettings = true }, {}) }
    }

    @Test
    fun remindersCanBeTurnedOnAndMoved() {
        show(canNotify = true)
        compose.onNodeWithContentDescription("Weigh-in").performScrollTo().assertIsOff().performClick().assertIsOn()
        assertEquals(setOf(ReminderKind.Weight), settings.on)
        compose.onNodeWithContentDescription("Weigh-in: ", substring = true).performClick()
        compose.onNodeWithText("OK").performClick()
        assertEquals(ReminderKind.Weight.usualTime, settings.times[ReminderKind.Weight])
        compose.onNodeWithContentDescription("Water").performScrollTo().performClick()
        compose.onNodeWithText("3 hours").performScrollTo().performClick()
        assertEquals(3, settings.waterEveryHours)
        compose.onNodeWithText("Notifications are off", substring = true).assertDoesNotExist()
    }

    @Test
    fun explainsWhenNotificationsAreBlocked() {
        settings = ReminderSettings(on = setOf(ReminderKind.Lunch))
        show(canNotify = false)
        compose.onNodeWithText("Notifications are off", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(true, openedSettings)
        // Nothing is promised that can't come.
        compose.onNodeWithText("Next reminder").assertDoesNotExist()
    }

    @Test
    fun theCardSuggestsAStartAndShowsWhatComesNext() {
        show(canNotify = true)
        compose.onNodeWithText("Remind me to weigh in").performClick()
        assertEquals(setOf(ReminderKind.Weight), settings.on)
        compose.onNodeWithText("Weigh-in at", substring = true).assertIsDisplayed()
        compose.onNodeWithText("in 19 h 15 min").assertIsDisplayed()
        compose.onNodeWithContentDescription("Lunch").performScrollTo().performClick()
        compose.onNodeWithText("in 1 h 45 min").performScrollTo().assertIsDisplayed()
        // The switch shows it's on, and turning it off brings the weigh-in back.
        compose.onNodeWithContentDescription("Lunch").performScrollTo().assertIsOn().performClick()
        compose.onNodeWithText("in 19 h 15 min").performScrollTo().assertIsDisplayed()
    }
}
