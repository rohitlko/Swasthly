package com.rohitlko.swasthly.ui.habits

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.activity.ComponentActivity
import com.rohitlko.swasthly.data.habits.HabitColor
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitIcon
import com.rohitlko.swasthly.data.habits.HabitType
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek

/** Needs the device set to US English. */
class HabitFormTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: HabitDetails? = null
    private var closed = 0
    private val everyDay = DayOfWeek.entries.toSet()

    private fun show(original: HabitDetails? = null) = compose.setContent {
        SwasthlyTheme { HabitFormContent(original, onSave = { saved = it }, onBack = { closed++ }) }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun tapIcon(label: String) = compose.onNodeWithContentDescription(label).performScrollTo().performClick()
    private fun save() = compose.onNodeWithText("Save").performClick()

    @Test
    fun addsAHabitWithEverything() {
        show()
        save()
        compose.onNodeWithText("Enter a name").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("What is the habit?").performTextInput(" Read ")
        compose.onNodeWithText("Description (optional)").performScrollTo().performTextInput("In bed")
        tap("Choose an icon")
        tapIcon("Reading")
        tapIcon("Blue").assertIsSelected()
        tap("Daily amount")
        save()
        compose.onNodeWithText("Enter a number from 1 to 10,000").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("At least").performScrollTo().performTextInput("20")
        tap("pages")
        tap("Sun")
        save()
        compose.runOnIdle {
            assertEquals(
                HabitDetails(
                    "Read", everyDay - DayOfWeek.SUNDAY, "In bed", HabitIcon.Read, HabitColor.Blue, HabitType.Build, 20, "pages",
                ),
                saved,
            )
        }
    }

    @Test
    fun aQuitHabitHasItsOwnIdeasAndALimit() {
        show()
        tap("Quit a habit")
        tap("Less coffee")
        tap("Daily limit")
        compose.onNodeWithText("At most").performScrollTo().performTextInput("2")
        tap("cups")
        save()
        val expected = HabitDetails("Less coffee", everyDay, icon = HabitIcon.Coffee, type = HabitType.Quit, target = 2, unit = "cups")
        compose.runOnIdle { assertEquals(expected, saved) }
    }

    @Test
    fun editingKeepsEverythingElseAndAsksBeforeLeaving() {
        val original = HabitDetails("Read", everyDay, "In bed", HabitIcon.Read, HabitColor.Pink, target = 20, unit = "pages")
        show(original)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.runOnIdle { assertEquals(1, closed) }

        compose.onNodeWithText("Read").performTextReplacement("Read a book")
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Keep editing").performClick()
        compose.runOnIdle { assertEquals(1, closed) }
        tap("Just do it")
        save()
        compose.runOnIdle { assertEquals(original.copy(name = "Read a book", target = null, unit = ""), saved) }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Leave").performClick()
        compose.runOnIdle { assertEquals(2, closed) }
    }
}
