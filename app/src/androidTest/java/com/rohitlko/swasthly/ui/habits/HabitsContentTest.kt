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
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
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

    private var ticked: LocalDate? = null

    private fun update(id: String, change: (HabitItem) -> HabitItem) {
        state = state.copy(habits = state.habits!!.map { if (it.id == id) change(it) else it })
    }

    private fun setDone(id: String, day: LocalDate, isDone: Boolean) = update(id) {
        ticked = day
        it.copy(isDone = isDone, streaks = HabitStreaks(6, 12))
    }

    private fun save(id: String?, name: String, weekdays: Set<DayOfWeek>) {
        if (id != null) return update(id) { it.copy(name = name, weekdays = weekdays) }
        state = state.copy(
            habits = state.habits!! +
                HabitItem("h1", name, weekdays, HabitStreaks(0, 0), isPlanned = true, isDone = false),
        )
    }

    private fun clickInDialog(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performScrollTo().performClick()

    private fun clickInDialogButton(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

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

        compose.onNodeWithText("Edit").performClick()
        clickInDialog("Every day")
        clickInDialogButton("Save")
        compose.onNodeWithText("Every day").assertIsDisplayed()

        compose.onNodeWithText("Delete").performClick()
        clickInDialogButton("Cancel")
        compose.onNodeWithText("Meditate").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        clickInDialogButton("Delete")
        compose.onNodeWithText("Meditate").assertDoesNotExist()
    }

    @Test
    fun homeCardShowsOnlyTodaysHabits() {
        fun habit(id: String, name: String, today: Boolean) =
            HabitItem(id, name, setOf(DayOfWeek.FRIDAY), HabitStreaks(1, 3), isPlanned = today, isDone = false)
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

    @Test
    fun anOlderDayIsChosenInTheCalendar() {
        val today = state.shown.today
        state = state.copy(
            habits = listOf(HabitItem("h1", "Walk", DayOfWeek.entries.toSet(), HabitStreaks(1, 3), isPlanned = true, isDone = false)),
            shares = mapOf(today.minusDays(17) to DayShare(done = 1, planned = 2)),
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
        compose.onNodeWithText("Current streak").assertIsDisplayed()
        compose.onNodeWithText("4 days").assertIsDisplayed()
        compose.onNodeWithText("9 days").assertIsDisplayed()
        compose.onNodeWithText("December 2026").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show calendar").performClick()
        compose.onNodeWithContentDescription("Saturday, 26 December: no habits planned").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Tuesday, 8 December: 1 of 2 habits done").performClick().assertIsSelected()
        compose.onNodeWithText("Tue, 8 December").assertIsDisplayed()
        compose.onNodeWithText("Walk").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(today.minusDays(17), ticked) }
        compose.onNodeWithContentDescription("Previous month").performScrollTo().performClick()
        compose.onNodeWithText("November 2026").assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide calendar").performClick()
        compose.onNodeWithText("November 2026").assertDoesNotExist()
    }
}
