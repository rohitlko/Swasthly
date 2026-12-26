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
    fun `everything the user fills in is read back`() {
        val details = HabitDetails(
            name = "Read", weekdays = setOf(DayOfWeek.FRIDAY), description = "At night", icon = HabitIcon.Read,
            color = HabitColor.Blue, type = HabitType.Build, target = 20, unit = "pages",
        )
        val saved = details.toFields() + ("amounts" to mapOf("2026-12-25" to 12L, "broken" to 1L, "2026-12-24" to "x"))
        val habit = saved.toHabit("h1")!!
        assertEquals(details, habit.details)
        assertEquals(mapOf(LocalDate.of(2026, 12, 25) to 12), habit.amounts)
        assertEquals(12, habit.amountOn(LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun `unknown looks and impossible targets fall back`() {
        val strange = mapOf("icon" to "Rocket", "color" to 5L, "type" to "Maybe", "target" to 0L)
        assertEquals(fields.toHabit("h1"), (fields + strange).toHabit("h1"))
    }

    @Test
    fun `a removed target or description isn't saved`() {
        val plain = HabitDetails("Walk", setOf(DayOfWeek.MONDAY), unit = "pages").toFields()
        assertNull(plain["target"])
        assertNull(plain["unit"])
        assertNull(plain["description"])
    }

    @Test
    fun `a habit without a name or valid days is ignored instead of crashing`() {
        assertNull((fields - "name").toHabit("h1"))
        assertNull((fields + ("weekdays" to listOf(0L, 9L))).toHabit("h1"))
    }
}
