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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitDetails
import com.rohitlko.swasthly.data.habits.HabitType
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
    private val forms = mutableListOf<String?>()
    private val stats = mutableListOf<String>()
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

    private fun setAmount(id: String, day: LocalDate, amount: Int) = update(id) {
        val isDone = amount >= it.habit.details.target!!
        val dates = if (isDone) it.habit.doneDates + day else it.habit.doneDates - day
        it.copy(it.habit.copy(doneDates = dates, amounts = it.habit.amounts + (day to amount)), isDone = isDone)
    }

    private val today get() = state.shown.today

    private fun item(details: HabitDetails, vararg done: LocalDate) = HabitItem(
        Habit(details.name, details, done.toSet(), createdOn = today.minusMonths(2)),
        HabitStreaks(1, 3), isPlanned = true, isDone = false,
    )

    private fun show(vararg habits: HabitItem) {
        state = state.copy(habits = habits.toList(), streaks = HabitStreaks(current = 4, best = 9))
        compose.setContent {
            SwasthlyTheme {
                HabitsContent(
                    state = state,
                    onChoose = { state = state.copy(shown = state.shown.choose(it)) },
                    onMoveMonth = { state = state.copy(shown = state.shown.moveMonth(it)) },
                    onSetDone = ::setDone,
                    onSetAmount = ::setAmount,
                    onOpenForm = { forms += it },
                    onOpenStats = { stats += it },
                    onDelete = { id -> state = state.copy(habits = state.habits!!.filter { it.id != id }) },
                    onBack = {},
                )
            }
        }
    }

    private fun clickInDialogButton(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    private fun openMenu(item: String) {
        compose.onNodeWithContentDescription("More for Meditate").performScrollTo().performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun day(text: String, habit: String = "Walk") = compose.onNodeWithContentDescription("$habit: $text")

    @Test
    fun tickEditAndDelete() {
        show(item(HabitDetails("Meditate", setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), description = "Ten quiet minutes")))
        compose.onNodeWithText("Ten quiet minutes").assertIsDisplayed()
        // The circle ticks, and the text opens the habit's own page.
        compose.onNodeWithContentDescription("Meditate").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { assertEquals(emptyList<String>(), stats) }
        compose.onNodeWithText("Mon, Fri").performClick()
        compose.runOnIdle { assertEquals(listOf("Meditate"), stats) }
        compose.onNodeWithContentDescription("Meditate").assertIsOn()
        compose.onNodeWithText("🔥 6 days · Best 12").assertIsDisplayed()

        openMenu("Edit")
        compose.onNodeWithText("Add a habit").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("Meditate", null), forms) }

        openMenu("Delete")
        clickInDialogButton("Cancel")
        compose.onNodeWithText("Meditate").assertIsDisplayed()
        openMenu("Delete")
        clickInDialogButton("Delete")
        compose.onNodeWithText("Meditate").assertDoesNotExist()
    }

    @Test
    fun amountsAddUpToTheTarget() {
        show(item(HabitDetails("Walk", DayOfWeek.entries.toSet(), target = 20, unit = "minutes")))
        val add = compose.onNodeWithContentDescription("Add 5 minutes to Walk")
        repeat(3) { add.performClick() }
        compose.onNodeWithText("15 of 20 minutes · Every day").assertIsDisplayed()
        add.performClick()
        compose.onNodeWithText("20 of 20 minutes · Every day").assertIsDisplayed()

        // Once reached, the button opens the exact amount.
        compose.onNodeWithContentDescription("Change the amount of Walk").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("8")
        clickInDialogButton("Save")
        compose.onNodeWithText("8 of 20 minutes · Every day").assertIsDisplayed()

        // An older day asks for its amount too.
        day("Tuesday, 22 December, 0 of 20 minutes").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("30")
        clickInDialogButton("Save")
        day("Tuesday, 22 December, 30 of 20 minutes").assertExists()
        compose.runOnIdle { assertEquals(setOf(today.minusDays(3)), state.habits!!.single().habit.doneDates) }
    }

    @Test
    fun aQuitHabitIsTickedWithItsLimit() {
        show(item(HabitDetails("Coffee", DayOfWeek.entries.toSet(), type = HabitType.Quit, target = 2, unit = "cups")))
        compose.onNodeWithText("At most 2 cups · Every day").assertIsDisplayed()
        compose.onNodeWithContentDescription("Coffee").assertIsOff().performClick().assertIsOn()
        day("Tuesday, 22 December", "Coffee").assertIsOff().performClick().assertIsOn()
    }

    @Test
    fun homeCardShowsOnlyTodaysHabits() {
        fun habit(id: String, name: String, today: Boolean) =
            HabitItem(Habit(id, name, setOf(DayOfWeek.FRIDAY), emptySet()), HabitStreaks(1, 3), isPlanned = today, isDone = false)
        state = state.copy(habits = listOf(habit("h1", "Walk", true), habit("h2", "Swim", false)))
        compose.setContent { SwasthlyTheme { HabitsCard(state, onSetDone = ::setDone, onSetAmount = ::setAmount, onOpenHabits = { opened++ }) } }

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
        val days = DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY
        show(item(HabitDetails("Walk", days)), item(HabitDetails("Read", days), today.minusDays(17)))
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
