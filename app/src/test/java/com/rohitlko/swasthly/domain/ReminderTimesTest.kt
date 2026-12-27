package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderTimesTest {

    private val day = LocalDate.of(2026, 12, 31)
    private fun at(hour: Int, minute: Int = 0) = day.atTime(hour, minute)
    private val water = ReminderSettings(on = setOf(ReminderKind.Water))

    @Test
    fun `everything is off at first`() {
        ReminderKind.entries.forEach { assertNull(ReminderSettings().next(it, at(6))) }
    }

    @Test
    fun `reminds today, or tomorrow once the time has come`() {
        val settings = ReminderSettings(setOf(ReminderKind.Weight), mapOf(ReminderKind.Weight to LocalTime.of(6, 30)))
        assertEquals(at(6, 30), settings.next(ReminderKind.Weight, at(6, 29)))
        assertEquals(LocalDateTime.of(2027, 1, 1, 6, 30), settings.next(ReminderKind.Weight, at(6, 30)))
        assertNull(settings.next(ReminderKind.Habits, at(6)))
    }

    @Test
    fun `water repeats between its times`() {
        assertEquals(at(10), water.next(ReminderKind.Water, at(3)))
        assertEquals(at(14), water.next(ReminderKind.Water, at(12, 5)))
        assertEquals(at(20), water.next(ReminderKind.Water, at(18)))
        assertEquals(day.plusDays(1).atTime(10, 0), water.next(ReminderKind.Water, at(20)))
    }

    @Test
    fun `water never runs past its end, or past midnight`() {
        assertEquals(listOf(10, 13, 16, 19), water.copy(waterEveryHours = 3).waterTimes().map { it.hour })
        assertEquals(listOf(10), water.copy(waterUntil = LocalTime.of(8, 0)).waterTimes().map { it.hour })
        val late = water.copy(times = mapOf(ReminderKind.Water to LocalTime.of(22, 0)), waterUntil = LocalTime.of(23, 59))
        assertEquals(listOf(22), late.waterTimes().map { it.hour })
    }

    @Test
    fun `a reminder from hours ago is dropped`() {
        assertFalse(isTooLate(at(9), at(9, 20)))
        assertTrue(isTooLate(at(9), at(11)))
    }

    @Test
    fun `the day in order, and what comes next`() {
        val day = java.time.LocalDate.of(2026, 12, 27)
        val settings = ReminderSettings(
            on = setOf(ReminderKind.Habits, ReminderKind.Water, ReminderKind.Weight),
            waterUntil = LocalTime.of(14, 0),
        )
        assertEquals(
            listOf("weight 07:00", "water 10:00", "water 12:00", "water 14:00", "habits 21:00"),
            settings.timeline().map { "${it.kind.key} ${it.time}" },
        )
        assertEquals(ReminderKind.Water to day.atTime(12, 0), settings.nextReminder(day.atTime(10, 0)))
        // After the last one, tomorrow's first.
        assertEquals(ReminderKind.Weight to day.plusDays(1).atTime(7, 0), settings.nextReminder(day.atTime(22, 0)))
        assertEquals(null, ReminderSettings().nextReminder(day.atTime(10, 0)))
    }
}
