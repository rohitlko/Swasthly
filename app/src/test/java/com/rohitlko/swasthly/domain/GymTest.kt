package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.gym.barbellCurl
import com.rohitlko.swasthly.data.gym.benchPress
import com.rohitlko.swasthly.data.gym.chestDay
import com.rohitlko.swasthly.data.gym.coreDay
import com.rohitlko.swasthly.data.gym.plank
import com.rohitlko.swasthly.data.gym.running
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.LocalDate
import java.time.YearMonth

class GymTest {

    /** A Monday. */
    private val today = LocalDate.of(2026, 12, 28)
    private val workouts = listOf(chestDay, coreDay)
    private val mondays = listOf(WeekPlan(today.minusWeeks(2), mapOf(MONDAY to "w1")))

    private fun plan(date: LocalDate, saved: SavedDay? = null, schedule: List<WeekPlan> = mondays) =
        planFor(date, today, saved, schedule, workouts)

    @Test
    fun `the weekly plan repeats, with rest days in between`() {
        val nextWeek = plan(today.plusWeeks(1))!!
        assertEquals("Chest and biceps", nextWeek.name)
        assertEquals(listOf(BodyPart.Chest, BodyPart.Biceps), nextWeek.bodyParts)
        assertTrue(plan(today.plusDays(1))!!.isRest)
    }

    @Test
    fun `nothing is planned before the plan started or without one`() {
        assertNull(plan(today.minusWeeks(3)))
        assertNull(plan(today, schedule = emptyList()))
        assertNull(plan(today, schedule = listOf(WeekPlan(today, emptyMap()))))
    }

    @Test
    fun `a new plan leaves the past alone`() {
        val changed = mondays.changedFrom(today, mapOf(MONDAY to "w2"))
        assertEquals("Chest and biceps", plan(today.minusWeeks(1), schedule = changed)!!.name)
        assertEquals("Core", plan(today, schedule = changed)!!.name)
        assertEquals(mapOf(MONDAY to "w2"), changed.current(today))
        // Changing it twice on one day keeps only the last one.
        assertEquals(2, changed.changedFrom(today, mapOf(DayOfWeek.FRIDAY to "w1")).size)
    }

    @Test
    fun `the schedule never outgrows what the rules allow`() {
        val many = (1L..150L).map { WeekPlan(today.minusDays(it), emptyMap()) }
        val changed = many.changedFrom(today, mapOf(MONDAY to "w1"))
        assertEquals(100, changed.size)
        assertEquals(mapOf(MONDAY to "w1"), changed.current(today))
    }

    @Test
    fun `a ticked day keeps what was done, even if the workout changes later`() {
        val done = SavedDay(today, "w1", "Old name", listOf(DayExercise(plank.withUsualTarget(), isDone = true)))
        val shown = plan(today, done)!!
        assertEquals("Old name", shown.name)
        assertTrue(shown.isComplete)
        assertEquals(listOf(BodyPart.Core), shown.doneBodyParts)
    }

    @Test
    fun `an unticked coming day follows its workout, a past one doesn't`() {
        val chosen = SavedDay(today, "w2", "Old name", listOf(DayExercise(benchPress.withUsualTarget())))
        assertEquals("Core", plan(today, chosen)!!.name)
        val past = chosen.copy(date = today.minusDays(1))
        assertEquals("Old name", plan(past.date, past)!!.name)
        // Its workout was deleted.
        assertEquals("Old name", plan(today, chosen.copy(workoutId = "gone"))!!.name)
    }

    @Test
    fun `a chosen rest day beats the weekly plan`() {
        val shown = plan(today, SavedDay(today, null, "", emptyList()))!!
        assertTrue(shown.isRest)
        assertTrue(shown.isSaved)
        assertFalse(shown.isComplete)
    }

    @Test
    fun `usual targets fit the kind of exercise`() {
        val curl = barbellCurl.withUsualTarget()
        assertEquals(3, curl.sets)
        assertEquals(8..12, curl.reps)
        assertNull(curl.seconds)
        assertEquals(30, plank.withUsualTarget().seconds)
        assertNull(plank.withUsualTarget().reps)
        assertEquals(1, running.withUsualTarget().sets)
        assertEquals(600, running.withUsualTarget().seconds)
    }

    @Test
    fun `calendars are whole weeks from Monday`() {
        assertEquals(today, weekOf(today.plusDays(6)).first())
        val february = calendarOf(YearMonth.of(2027, 2))
        assertEquals(28, february.size)
        val december = calendarOf(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 11, 30), december.first())
        assertEquals(LocalDate.of(2027, 1, 3), december.last())
    }
}
