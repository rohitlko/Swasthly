package com.rohitlko.swasthly.ui.habits

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import com.rohitlko.swasthly.data.habits.Habit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Needs the device set to US English. */
class HabitsContentTest {

    @get:Rule
    val compose = createComposeRule()

    private var opened = 0
    private var state by mutableStateOf(
        HabitsState(ShownDay(LocalDate.of(2026, 12, 25)), isLoading = false, habits = emptyList()),
    )

    private fun update(id: String, change: (HabitItem) -> HabitItem) {
        state = state.copy(habits = state.habits!!.map { if (it.id == id) change(it) else it })
    }

    private fun setDone(id: String, day: LocalDate, isDone: Boolean) = update(id) {
        val dates = if (isDone) it.habit.doneDates + day else it.habit.doneDates - day
        it.copy(it.habit.copy(doneDates = dates), HabitStreaks(6, 12), isDone = state.shown.day in dates)
    }

    private fun save(id: String?, name: String, weekdays: Set<DayOfWeek>) {
        if (id != null) return update(id) { it.copy(it.habit.copy(name = name, weekdays = weekdays)) }
        state = state.copy(
            habits = state.habits!! +
                HabitItem(Habit("h1", name, weekdays, emptySet()), HabitStreaks(0, 0), isPlanned = true, isDone = false),
        )
    }

    private fun clickInDialog(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performScrollTo().performClick()

    private fun clickInDialogButton(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    private fun openMenu(item: String) {
        compose.onNodeWithContentDescription("More for Meditate").performScrollTo().performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun day(text: String) = compose.onNodeWithContentDescription("Walk: $text")

    @Test
    fun addTickEditAndDelete() {
        compose.setContent {
            SwasthlyTheme {
                HabitsContent(
                    state = state,
                    onChoose = {}, onMoveMonth = {},
                    onSetDone = ::setDone,
                    onSave = ::save,
                    onDelete = { id -> state = state.copy(habits = state.habits!!.filter { it.id != id }) },
                    onBack = {},
                )
            }
        }

        compose.onNodeWithText("Add a habit").performClick()
        clickInDialogButton("Save")
        compose.onNodeWithText("Enter a name").assertIsDisplayed()
        clickInDialog("Meditate")
        clickInDialog("Every day")
        clickInDialogButton("Save")
        compose.onNodeWithText("Choose at least one day").performScrollTo().assertIsDisplayed()
        clickInDialog("Mon")
        clickInDialog("Fri")
        clickInDialogButton("Save")

        compose.onNodeWithText("No streak yet").assertIsDisplayed()
        compose.onNodeWithText("Mon, Fri").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("🔥 6 days · Best 12").assertIsDisplayed()

        openMenu("Edit")
        clickInDialog("Every day")
        clickInDialogButton("Save")
        compose.onNodeWithText("Every day").assertIsDisplayed()

        openMenu("Delete")
        clickInDialogButton("Cancel")
        compose.onNodeWithText("Meditate").assertIsDisplayed()
        openMenu("Delete")
        clickInDialogButton("Delete")
        compose.onNodeWithText("Meditate").assertDoesNotExist()
    }

    @Test
    fun homeCardShowsOnlyTodaysHabits() {
        fun habit(id: String, name: String, today: Boolean) =
            HabitItem(Habit(id, name, setOf(DayOfWeek.FRIDAY), emptySet()), HabitStreaks(1, 3), isPlanned = today, isDone = false)
        state = state.copy(habits = listOf(habit("h1", "Walk", true), habit("h2", "Swim", false)))
        compose.setContent { SwasthlyTheme { HabitsCard(state, onSetDone = ::setDone, onOpenHabits = { opened++ }) } }

        compose.onNodeWithText("Swim").assertDoesNotExist()
        compose.onNodeWithText("🔥 1 day · Best 3").assertIsDisplayed()
        // Ticking stays on Today, and the rest of the card opens the page.
        compose.onNodeWithText("Walk").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { assertEquals(0, opened) }
        // The card is one element: tap its title, because the middle is a button of its own.
        compose.onNodeWithText("Today's habits").performTouchInput { click(Offset(centerX, 24.dp.toPx())) }
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithText("Walk").assertIsOn()
    }

    private fun showWalkAndRead() {
        val today = state.shown.today
        fun habit(id: String, name: String, vararg done: LocalDate) = HabitItem(
            Habit(id, name, DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY, done.toSet(), createdOn = today.minusMonths(2)),
            HabitStreaks(1, 3), isPlanned = true, isDone = false,
        )
        state = state.copy(
            habits = listOf(habit("h1", "Walk"), habit("h2", "Read", today.minusDays(17))),
            streaks = HabitStreaks(current = 4, best = 9),
        )
        compose.setContent {
            SwasthlyTheme {
                HabitsContent(
                    state = state,
                    onChoose = { state = state.copy(shown = state.shown.choose(it)) },
                    onMoveMonth = { state = state.copy(shown = state.shown.moveMonth(it)) },
                    onSetDone = ::setDone, onSave = ::save, onDelete = {}, onBack = {},
                )
            }
        }
    }

    @Test
    fun anOlderDayIsChosenInTheCalendar() {
        showWalkAndRead()
        compose.onNodeWithText("Current streak").assertIsDisplayed()
        compose.onNodeWithText("4 days").assertIsDisplayed()
        compose.onNodeWithText("9 days").assertIsDisplayed()
        compose.onNodeWithText("December 2026").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show calendar").performClick()
        compose.onNodeWithContentDescription("Saturday, 26 December: no habits planned").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Tuesday, 8 December: 1 of 2 habits done").performClick().assertIsSelected()

        // The date stays on screen, and the seven circles end on it.
        compose.onNodeWithText("Add a habit").performScrollTo()
        compose.onNodeWithText("Tue, 8 December").assertIsDisplayed()
        day("Wednesday, 9 December").assertDoesNotExist()
        day("Tuesday, 8 December").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithContentDescription("Tuesday, 8 December: 2 of 2 habits done").assertExists()

        compose.onNodeWithContentDescription("Previous month").performScrollTo().performClick()
        compose.onNodeWithText("November 2026").assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide calendar").performClick()
        compose.onNodeWithText("November 2026").assertDoesNotExist()
        compose.onNodeWithText("Today").performClick()
        day("Friday, 25 December").assertExists()
    }

    @Test
    fun oldDaysAreTickedInTheCardsOwnCalendar() {
        showWalkAndRead()
        compose.onNodeWithContentDescription("Show calendar of Walk").performClick()
        compose.onNodeWithText("0 of 21 days done").assertExists()
        day("Sunday, 20 December").assertIsNotEnabled()
        day("Saturday, 26 December").assertIsNotEnabled()
        day("Wednesday, 2 December").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithText("1 of 21 days done").assertExists()
        compose.onNodeWithContentDescription("Previous month").performScrollTo().performClick()
        day("Tuesday, 10 November").performScrollTo().performClick().assertIsOn().performClick().assertIsOff()

        // The page still shows today, and the other card has no calendar.
        compose.onNodeWithText("Today").assertIsDisplayed()
        compose.onNodeWithContentDescription("Read: Wednesday, 2 December").assertDoesNotExist()
        compose.onNodeWithContentDescription("Hide calendar of Walk").performScrollTo().performClick()
        day("Friday, 25 December").assertExists()
    }
}
