package com.rohitlko.swasthly.ui.steps

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class StepsScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 28)
    private var did = ""
    private val links = StepsLinks({ did = "connect" }, { did = "install" }, { did = "open" })
    private var state by mutableStateOf(
        StepsState(
            ShownDay(today), StepsAccess.Connected, isLoading = false, firstDay = today.minusDays(29),
            days = mapOf(today to 5_700, today.minusDays(1) to 9_100, today.minusDays(3) to 4_000),
        ),
    )

    @Test
    fun theHomeCardFitsThePhone() {
        compose.setContent { SwasthlyTheme { StepsCard(state, links, { did = "page" }, { did = "not now" }) } }
        compose.onNodeWithText("5,700").assertIsDisplayed().performClick()
        assertEquals("page", did)
        // Nobody knows whether it's really zero.
        state = state.copy(days = emptyMap())
        compose.onNodeWithText("No steps counted yet today").assertIsDisplayed()
        compose.onNodeWithText("0").assertDoesNotExist()
        state = state.copy(access = StepsAccess.NeedsPermission)
        compose.onNodeWithText("Connect steps").performClick()
        assertEquals("connect", did)
        compose.onNodeWithText("Not now").performClick()
        assertEquals("not now", did)
        state = state.copy(wasRefused = true)
        compose.onNodeWithText("Open Health Connect").performClick()
        assertEquals("open", did)
        state = state.copy(access = StepsAccess.NeedsInstall)
        compose.onNodeWithText("Install Health Connect").performClick()
        assertEquals("install", did)
    }

    @Test
    fun thePageShowsAnyDayAndChangesTheGoal() {
        compose.setContent {
            SwasthlyTheme {
                StepsContent(
                    state, links, { state = state.copy(shown = state.shown.choose(it)) },
                    { state = state.copy(shown = state.shown.moveMonth(it)) }, { state = state.copy(goal = it) }, { did = "off" }, {},
                )
            }
        }
        compose.onNodeWithText("2,300 to go").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous day").performClick()
        compose.onNodeWithText("Goal reached").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous day").performClick()
        compose.onNodeWithText("No steps were counted on this day").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous day").performClick()
        compose.onNodeWithText("50% of your goal").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show calendar").performClick()
        compose.onNodeWithText("6,550 steps a day, on average over 2 days").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide calendar").performClick()
        compose.onNodeWithText("Change goal").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Less: Daily goal").performClick()
        compose.onNodeWithText("Save").performClick()
        assertEquals(7_500, state.goal)
        compose.onNodeWithText("Turn off steps").performScrollTo().performClick()
        assertEquals("off", did)
        state = state.copy(days = emptyMap(), phoneCounts = true)
        compose.onNodeWithText("No steps yet").performScrollTo().assertIsDisplayed()
    }
}
