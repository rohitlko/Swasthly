package com.rohitlko.swasthly.ui.habits

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Needs the device set to US English. */
class HabitsContentTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(
        HabitsState(today = LocalDate.of(2026, 12, 25), isLoading = false, habits = emptyList()),
    )

    private fun update(id: String, change: (HabitItem) -> HabitItem) {
        state = state.copy(habits = state.habits!!.map { if (it.id == id) change(it) else it })
    }

    private fun setDone(id: String, day: LocalDate, isDone: Boolean) = update(id) {
        if (day == state.today) {
            it.copy(isDoneToday = isDone, streaks = HabitStreaks(6, 12))
        } else {
            it.copy(isDoneYesterday = isDone)
        }
    }

    private fun save(id: String?, name: String, weekdays: Set<DayOfWeek>) {
        if (id != null) return update(id) { it.copy(name = name, weekdays = weekdays) }
        state = state.copy(
            habits = state.habits!! +
                HabitItem("h1", name, weekdays, HabitStreaks(0, 0), true, false, true, false),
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

        compose.onNodeWithText("Mon, Fri").assertIsDisplayed()
        compose.onNodeWithText("No streak yet").assertIsDisplayed()
        compose.onNodeWithText("Today").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Yesterday").performClick().assertIsOn()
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
            HabitItem(id, name, setOf(DayOfWeek.FRIDAY), HabitStreaks(1, 3), today, false, false, false)
        state = state.copy(habits = listOf(habit("h1", "Walk", true), habit("h2", "Swim", false)))
        compose.setContent { SwasthlyTheme { HabitsCard(state, onSetDone = ::setDone, onOpenHabits = {}) } }

        compose.onNodeWithText("Swim").assertDoesNotExist()
        compose.onNodeWithText("🔥 1 day · Best 3").assertIsDisplayed()
        compose.onNodeWithText("Walk").assertIsOff().performClick().assertIsOn()
    }
}
