package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.habits.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `half a week is compared with half a week`() {
        val week = periodOf(ProgressRange.Week, today, 0)
        val before = periodBefore(ProgressRange.Week, today, 0)!!
        assertEquals(Dates(day(14), day(20)), before)
        assertEquals(Dates(day(14), day(16)), before.upToSamePoint(week, today))
        // A period that's over is compared with a whole one.
        val older = periodBefore(ProgressRange.Week, today, 1)!!
        assertEquals(older, older.upToSamePoint(before, today))
        // February ends before the 31st.
        val march = LocalDate.of(2027, 3, 31)
        val february = periodBefore(ProgressRange.Month, march, 0)!!
        assertEquals(february, february.upToSamePoint(periodOf(ProgressRange.Month, march, 0), march))
        assertNull(periodBefore(ProgressRange.ThreeMonths, today, 0))
    }

    @Test
    fun `a habit's share leaves out an open today and the future`() {
        val habit = Habit("1", "Walk", DayOfWeek.entries.toSet(), setOf(day(21)), day(20))
        assertEquals(DayShare(1, 2), habit.shareIn(Dates(day(21), day(27)), today))
        assertEquals(DayShare(2, 3), habit.copy(doneDates = setOf(day(21), today)).shareIn(Dates(day(21), day(27)), today))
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
    fun `ticking a day before the habit existed doesn't make the days after it missed`() {
        val habit = Habit("1", "Walk", DayOfWeek.entries.toSet(), setOf(day(2)), createdOn = day(18))
        assertEquals(HabitDay.Done, habit.statusOf(day(2), today))
        assertEquals(HabitDay.NotPlanned, habit.statusOf(day(3), today))
        assertEquals(HabitDay.Missed, habit.statusOf(day(18), today))
    }

    @Test
    fun `a past day can be ticked if the habit is for that weekday`() {
        val habit = Habit("1", "Walk", DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY, setOf(day(13)), createdOn = day(18))
        assertTrue(habit.canTick(today, today))
        assertTrue(habit.canTick(day(2), today))
        assertFalse(habit.canTick(day(20), today))
        assertFalse(habit.canTick(today.plusDays(1), today))
        // Ticked on a Sunday, before the weekdays changed.
        assertTrue(habit.canTick(day(13), today))
    }

    @Test
    fun `the plus button needs only a few taps`() {
        assertEquals(listOf(1, 1, 5, 5, 20, 1_000), listOf(1, 12, 20, 90, 250, 10_000).map(::addStep))
    }

    @Test
    fun `the last open habit completes a day`() {
        val everyDay = DayOfWeek.entries.toSet()
        val walk = Habit("1", "Walk", everyDay, setOf(day(21)), createdOn = day(1))
        val read = Habit("2", "Read", everyDay, emptySet(), createdOn = day(1))
        assertTrue(listOf(walk, read).isCompletedBy("2", day(21), today))
        assertFalse(listOf(walk, read).isCompletedBy("2", day(22), today))
        assertFalse(listOf(walk).isCompletedBy("1", day(21), today))
        assertFalse(listOf(walk).isCompletedBy("gone", day(21), today))
    }

    @Test
    fun `all habits share a streak`() {
        val everyDay = DayOfWeek.entries.toSet()
        val end = day(23)
        val walk = Habit("1", "Walk", everyDay, (16..22).map(::day).toSet() - day(18), createdOn = day(16))
        assertEquals(HabitStreaks(current = 4, best = 4), listOf(walk).sharedStreaks(end))
        // Added on the 20th: it doesn't count before, and it was missed on the 21st.
        val read = Habit("2", "Read", everyDay, setOf(day(20), day(22)), createdOn = day(20))
        assertEquals(HabitStreaks(current = 1, best = 2), listOf(walk, read).sharedStreaks(end))
        assertEquals(DayShare(done = 1, planned = 2), listOf(walk, read).shareOf(day(21), end))
        assertEquals(DayShare(done = 1, planned = 1), listOf(walk, read).shareOf(day(16), end))
        assertNull(listOf(walk, read).shareOf(day(15), end))
        assertEquals(HabitStreaks(current = 0, best = 0), emptyList<Habit>().sharedStreaks(end))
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
