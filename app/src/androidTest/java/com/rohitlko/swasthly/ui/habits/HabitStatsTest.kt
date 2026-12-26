package com.rohitlko.swasthly.ui.habits

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitType
import com.rohitlko.swasthly.domain.calculateStreaks
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Needs the device set to US English. */
class HabitStatsTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val everyDay = DayOfWeek.entries.toSet()
    private var habit by mutableStateOf(Habit("h1", "Walk", everyDay, emptySet()))
    private var edits = 0

    private fun show(shown: Habit) {
        habit = shown
        compose.setContent {
            SwasthlyTheme {
                HabitStatsContent(
                    habit = habit,
                    streaks = calculateStreaks(habit.doneDates, habit.weekdays, today),
                    today = today,
                    error = null,
                    onSetDone = { day, done ->
                        habit = habit.copy(doneDates = if (done) habit.doneDates + day else habit.doneDates - day)
                    },
                    onSetAmount = { day, amount ->
                        val isDone = amount >= habit.details.target!!
                        habit = habit.copy(
                            doneDates = if (isDone) habit.doneDates + day else habit.doneDates - day,
                            amounts = habit.amounts + (day to amount),
                        )
                    },
                    onEdit = { edits++ },
                    onBack = {},
                )
            }
        }
    }

    private fun sees(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    /** Today, a Friday, is in the last column on screen. Other days are counted from there. */
    private fun tapGrid(description: String, weeksAgo: Int, row: Int) =
        compose.onNodeWithContentDescription(description).performScrollTo().performTouchInput {
            val cell = 21.5.dp.toPx()
            click(Offset(width - cell * (weeksAgo + 0.5f), height - cell * (7 - row - 0.5f)))
        }

    @Test
    fun showsTheNumbersAndChangesADay() {
        show(Habit("h1", "Walk", everyDay, (21..24).map { today.withDayOfMonth(it) }.toSet(), createdOn = today.withDayOfMonth(16)))
        sees("Walk")
        sees("44%")
        sees("Days done")
        sees("Days done per month in 2026")
        compose.onNodeWithContentDescription("Previous year").assertIsNotEnabled()
        compose.onNodeWithContentDescription("December: 44% · 4 of 9 days").assertExists()

        tapGrid("2026: 4 days done", weeksAgo = 1, row = 6)
        sees("Sun, 20 December")
        sees("Missed")
        compose.onNodeWithText("Tick it").performScrollTo().performClick()
        sees("Done")
        sees("56%")
        compose.runOnIdle { assertEquals(5, habit.doneDates.size) }
        compose.onNodeWithText("Untick it").performScrollTo().performClick()
        sees("44%")

        compose.onNodeWithText("Edit").performClick()
        compose.runOnIdle { assertEquals(1, edits) }
    }

    @Test
    fun amountsAndEarlierYears() {
        show(
            Habit(
                "h1", HabitDetails("Read", everyDay, target = 20, unit = "pages"), setOf(LocalDate.of(2025, 3, 3)),
                createdOn = LocalDate.of(2025, 3, 1), amounts = mapOf(LocalDate.of(2025, 3, 3) to 30, today.minusDays(1) to 10),
            ),
        )
        sees("40 pages")
        sees("20 pages a day on average, from 2 days")
        tapGrid("2026: 0 days done", weeksAgo = 0, row = 3)
        sees("10 of 20 pages")
        compose.onNodeWithText("Change").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("25")
        compose.onNodeWithText("Save").performClick()
        sees("55 pages")

        compose.onNodeWithContentDescription("Previous year").performScrollTo().performClick()
        compose.onNodeWithContentDescription("2025: 1 day done").assertExists()
        sees("Days done per month in 2025")
        compose.onNodeWithContentDescription("Previous year").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next year").assertIsEnabled()
    }

    @Test
    fun aQuitHabitTalksAboutBeingOnTrack() {
        show(Habit("h1", HabitDetails("Coffee", everyDay, type = HabitType.Quit, target = 2, unit = "cups"), setOf(today), createdOn = today))
        sees("At most 2 cups · Every day")
        sees("Days on track")
        sees("100%")
        tapGrid("2026: 1 day done", weeksAgo = 0, row = 4)
        sees("On track")
    }
}
