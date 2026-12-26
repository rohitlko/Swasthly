package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStatsTest {

    private val today = LocalDate.of(2026, 12, 25)
    private val everyDay = DayOfWeek.entries.toSet()
    private fun day(day: Int, month: Int = 12, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test
    fun `the rate counts planned days since the habit was added, and today only once it's done`() {
        val habit = Habit("1", "Walk", everyDay, setOf(day(21), day(22), day(24)), createdOn = day(21))
        assertEquals(HabitScore(done = 3, planned = 4), habit.totalScore(today))
        assertEquals(75, habit.totalScore(today).percent)
        assertEquals(HabitScore(4, 5), habit.copy(doneDates = habit.doneDates + today).totalScore(today))
    }

    @Test
    fun `days filled in from before the habit help, but the empty ones around them don't hurt`() {
        val habit = Habit("1", "Walk", everyDay, setOf(day(3, 5, 2025), day(24)), createdOn = day(24))
        assertEquals(HabitScore(2, 2), habit.totalScore(today))
        assertEquals(day(3, 5, 2025), habit.firstDay(today))
        assertEquals(HabitScore(1, 1), habit.monthScores(2025, today)[4])
    }

    @Test
    fun `nothing planned yet has no rate`() {
        val habit = Habit("1", "Walk", everyDay, emptySet(), createdOn = today)
        assertNull(habit.totalScore(today).percent)
        assertEquals(today, habit.firstDay(today))
        assertNull(habit.loggedAmounts())
    }

    @Test
    fun `every month has its own score, and coming months are empty`() {
        val mondays = setOf(DayOfWeek.MONDAY)
        val habit = Habit("1", "Swim", mondays, setOf(day(2, 11), day(9, 11), day(7)), createdOn = day(1, 11))
        val scores = habit.monthScores(2026, today)
        assertEquals(12, scores.size)
        assertEquals(HabitScore(2, 5), scores[10])
        assertEquals(HabitScore(1, 3), scores[11])
        assertTrue(scores.take(10).all { it.planned == 0 })
        assertTrue(habit.monthScores(2027, today).all { it.planned == 0 })
    }

    @Test
    fun `only logged amounts are added up`() {
        val habit = Habit(
            "1", HabitDetails("Read", everyDay, target = 20), setOf(day(1), day(2)),
            amounts = mapOf(day(2) to 25, day(3) to 6, day(4) to 0),
        )
        assertEquals(HabitAmounts(total = 31, days = 2), habit.loggedAmounts())
        assertEquals(16, habit.loggedAmounts()!!.average)
    }

    @Test
    fun `the grid has whole weeks with every day of the year once`() {
        for (year in listOf(2024, 2026, 2028)) {
            val weeks = weeksOf(year)
            assertTrue(weeks.all { it.size == 7 && it.first().dayOfWeek == DayOfWeek.MONDAY })
            assertEquals(LocalDate.of(year, 1, 1).lengthOfYear(), weeks.flatten().filter { it.year == year }.toSet().size)
            assertTrue(weeks.size in 53..54)
        }
    }
}
