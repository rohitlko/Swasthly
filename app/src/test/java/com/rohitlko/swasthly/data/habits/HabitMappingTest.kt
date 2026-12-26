package com.rohitlko.swasthly.data.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitMappingTest {

    private val fields = mapOf(
        "name" to "Walk",
        "weekdays" to listOf(1L, 7L),
        "doneDates" to listOf("2026-12-25", "broken", 5L),
    )

    @Test
    fun `reads a habit and skips broken dates`() {
        assertEquals(
            Habit(
                id = "h1",
                name = "Walk",
                weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY),
                doneDates = setOf(LocalDate.of(2026, 12, 25)),
            ),
            fields.toHabit("h1"),
        )
    }

    @Test
    fun `a habit without a name or valid days is ignored instead of crashing`() {
        assertNull((fields - "name").toHabit("h1"))
        assertNull((fields + ("weekdays" to listOf(0L, 9L))).toHabit("h1"))
    }
}
