package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ShownDayTest {

    private val today = LocalDate.of(2026, 12, 25)
    private val shown = ShownDay(today)

    @Test
    fun `follows today until a day is chosen`() {
        val tomorrow = today.plusDays(1)
        assertEquals(tomorrow, shown.copy(today = tomorrow).day)
        assertEquals(today, shown.choose(today.minusDays(3)).choose(today).copy(today = today).day)
        val older = shown.choose(today.minusDays(3)).copy(today = tomorrow)
        assertEquals(today.minusDays(3), older.day)
        assertFalse(older.isToday)
        assertTrue(shown.choose(today.minusDays(3)).choose(today).copy(today = tomorrow).isToday)
    }

    @Test
    fun `the future can't be chosen, but any past day can`() {
        assertEquals(today, shown.choose(today.plusDays(1)).day)
        assertEquals(LocalDate.of(2019, 2, 28), shown.choose(LocalDate.of(2019, 2, 28)).day)
        assertEquals(today, shown.choose(LocalDate.of(1999, 12, 31)).day)
    }

    @Test
    fun `browsing months keeps the day, and choosing a day shows its month`() {
        val browsed = shown.moveMonth(-2)
        assertEquals(YearMonth.of(2026, 10), browsed.month)
        assertEquals(today, browsed.day)
        assertFalse(browsed.isThisMonth)
        assertEquals(YearMonth.of(2026, 12), shown.moveMonth(1).month)
        assertEquals(YearMonth.of(2026, 9), browsed.choose(LocalDate.of(2026, 9, 30)).month)
        assertEquals(YearMonth.of(2000, 1), shown.moveMonth(-9_999).month)
    }
}
