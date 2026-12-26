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

class RemindersScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(ReminderSettings())
    private var openedSettings = false

    private fun show(canNotify: Boolean) = compose.setContent {
        SwasthlyTheme { RemindersContent(settings, canNotify, { settings = it }, { openedSettings = true }, {}) }
    }

    @Test
    fun remindersCanBeTurnedOnAndMoved() {
        show(canNotify = true)
        compose.onNodeWithContentDescription("Weigh-in").assertIsOff().performClick().assertIsOn()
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
    }
}
