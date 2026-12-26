package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate

class HabitStreaksTest {

    private val everyDay = DayOfWeek.entries.toSet()

    /** 25 December 2026 is a Friday. */
    private val friday = LocalDate.of(2026, 12, 25)

    /** The number of days before [friday]. */
    private fun done(vararg daysAgo: Long) = daysAgo.map { friday.minusDays(it) }.toSet()

    private fun check(current: Int, best: Int, done: Set<LocalDate>, days: Set<DayOfWeek> = everyDay) =
        assertEquals(HabitStreaks(current, best), calculateStreaks(done, days, friday))

    @Test
    fun `nothing done yet`() = check(0, 0, emptySet())

    @Test
    fun `days in a row count, including today`() = check(3, 3, done(0, 1, 2))

    @Test
    fun `today doesn't break the streak before it's over`() = check(2, 2, done(1, 2))

    @Test
    fun `missing yesterday starts again`() {
        check(0, 2, done(2, 3))
        check(1, 2, done(0, 2, 3))
    }

    @Test
    fun `the best streak is remembered`() = check(1, 4, done(0, 5, 6, 7, 8))

    @Test
    fun `days that weren't chosen don't break a streak`() {
        val days = setOf(MONDAY, WEDNESDAY, FRIDAY)
        check(4, 4, done(0, 2, 4, 7), days) // Fri, Wed, Mon, Fri
        check(1, 2, done(0, 4, 7), days) // Missed Wednesday
    }

    @Test
    fun `ticks on days that weren't chosen don't count`() = check(1, 1, done(0, 1), setOf(FRIDAY))

    @Test
    fun `ticks in the future are ignored`() = check(1, 1, done(0, -1))

    @Test
    fun `works across a new year and a leap day`() {
        val all = generateSequence(LocalDate.of(2027, 12, 30)) { it.plusDays(1) }
            .takeWhile { it <= LocalDate.of(2028, 3, 1) }.toSet()
        assertEquals(
            HabitStreaks(63, 63),
            calculateStreaks(all, everyDay, LocalDate.of(2028, 3, 1)),
        )
    }
}
