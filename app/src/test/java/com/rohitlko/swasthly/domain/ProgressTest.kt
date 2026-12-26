package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.habits.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ProgressTest {

    /** A Wednesday. */
    private val today = LocalDate.of(2026, 12, 23)
    private fun day(number: Int) = LocalDate.of(2026, 12, number)

    @Test
    fun `periods are whole weeks and months`() {
        assertEquals(Dates(day(21), day(27)), periodOf(ProgressRange.Week, today, 0))
        assertEquals(Dates(day(14), day(20)), periodOf(ProgressRange.Week, today, 1))
        val february = periodOf(ProgressRange.Month, LocalDate.of(2027, 3, 31), 1)
        assertEquals(Dates(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)), february)
        val quarter = periodOf(ProgressRange.ThreeMonths, today, 1)
        assertEquals(Dates(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30)), quarter)
    }

    @Test
    fun `weeks cover every day exactly once and stay inside`() {
        val dates = periodOf(ProgressRange.ThreeMonths, today, 0)
        val weeks = dates.slots(ProgressRange.ThreeMonths)
        assertEquals(dates.days, weeks.flatMap { it.days })
        assertTrue(weeks.drop(1).all { it.from.dayOfWeek == DayOfWeek.MONDAY })
        assertEquals(31, periodOf(ProgressRange.Month, today, 0).slots(ProgressRange.Month).size)
    }

    @Test
    fun `averages leave out today and empty days`() {
        val week = Dates(day(21), day(27))
        val values = mapOf(day(20) to 9_000.0, day(21) to 2_000.0, day(22) to 1_000.0, today to 100.0)
        assertEquals(1_500.0, values.averageIn(week, today)!!, 0.0)
        assertNull(mapOf(today to 100.0).averageIn(week, today))
        assertEquals(100.0, values.valueOf(Dates(today, today), today)!!, 0.0)
        assertEquals(1_500.0, values.valueOf(week, today)!!, 0.0)
        assertNull(values.valueOf(Dates(day(24), day(24)), today))
    }

    @Test
    fun `the trend smooths out single days`() {
        val entries = listOf(70.0, 71.0, 69.0, 70.0, 69.0, 68.0, 69.0).mapIndexed { i, kg -> WeightEntry(day(1 + i), kg) }
        val trend = entries.shuffled().trend()
        assertEquals(entries.map { it.day }, trend.map { it.day })
        assertEquals(70.0, trend.first().weightKg, 0.001)
        assertEquals(69.0, trend.last().weightKg, 0.001)
        assertEquals(-1.0, trend.trendChangeKg()!!, 0.001)
        assertNull(trend.take(4).trendChangeKg())
        assertNull(emptyList<WeightEntry>().trendChangeKg())
    }

    @Test
    fun `a far-away weigh-in doesn't pull the trend`() {
        val trend = listOf(WeightEntry(day(1), 80.0), WeightEntry(day(20), 70.0)).trend()
        assertEquals(listOf(80.0, 70.0), trend.map { it.weightKg })
    }

    @Test
    fun `a habit isn't missed before it existed or while today is open`() {
        val habit = Habit("1", "Walk", DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY, setOf(day(21)), createdOn = day(18))
        assertEquals(HabitDay.NotPlanned, habit.statusOf(day(17), today))
        assertEquals(HabitDay.Missed, habit.statusOf(day(18), today))
        assertEquals(HabitDay.NotPlanned, habit.statusOf(day(20), today))
        assertEquals(HabitDay.Done, habit.statusOf(day(21), today))
        assertEquals(HabitDay.Open, habit.statusOf(today, today))
        assertEquals(HabitDay.Open, habit.statusOf(day(24), today))
    }

    @Test
    fun `axis numbers are round and cover everything`() {
        assertEquals(listOf(0.0, 2_000.0, 4_000.0), axisTicks(0.0, 3_652.0))
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0), axisTicks(0.0, 3.0))
        val ticks = axisTicks(68.4, 71.2)
        assertTrue(ticks.first() <= 68.4 && ticks.last() >= 71.2 && ticks.size in 3..6)
        assertTrue(axisTicks(0.0, 0.0).size >= 2)
    }
}
