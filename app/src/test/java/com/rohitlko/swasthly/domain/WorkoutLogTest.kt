package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.gym.barbellCurl
import com.rohitlko.swasthly.data.gym.benchPress
import com.rohitlko.swasthly.data.gym.plank
import com.rohitlko.swasthly.data.gym.running
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutLogTest {

    private val today = LocalDate.of(2026, 12, 28)
    private val bench = DayExercise(benchPress.withUsualTarget())
    private val curl = DayExercise(barbellCurl.withUsualTarget())
    private val run = DayExercise(running.withUsualTarget())

    /** Sets finished at these minutes. */
    private fun DayExercise.at(vararg minutes: Int) =
        copy(sets = minutes.map { LoggedSet(10, null, 40.0, it * 60_000L) })

    @Test
    fun `enough sets tick the exercise, removing one unticks it`() {
        val two = bench.withSet(LoggedSet(10, null)).withSet(LoggedSet(9, null))
        assertFalse(two.isDone)
        val three = two.withSet(LoggedSet(8, null))
        assertTrue(three.isDone)
        assertFalse(three.withSetChanged(0, null).isDone)
        assertEquals(12, three.withSetChanged(2, LoggedSet(12, null)).sets[2].reps)
        assertEquals(three, three.withSetChanged(5, null))
    }

    @Test
    fun `the totals only count what was done`() {
        // 10 × 40 twice, and push-ups without a weight.
        val done = bench.copy(sets = listOf(LoggedSet(10, null, 40.0), LoggedSet(10, null, 40.0), LoggedSet(12, null)))
        assertEquals(800.0, liftedKg(listOf(done, run.copy(isDone = true))), 0.0)
        fun plan(minutes: Int?, vararg exercises: DayExercise) = DayPlan(today, "w", "Chest", exercises.toList(), true, minutes)
        val totals = listOf(plan(45, done, curl), plan(null, bench, curl), plan(null)).totals()
        assertEquals(GymTotals(1, 45, 800.0), totals)
        assertEquals(curl, plan(null, done.copy(isDone = true), curl).nextExercise)
        assertNull(plan(null, done.copy(isDone = true)).nextExercise)
    }

    @Test
    fun `a set can't be added without end`() {
        val full = (1..60).fold(bench) { day, _ -> day.withSet(LoggedSet(1, null)) }
        assertEquals(MAX_LOGGED_SETS, full.sets.size)
    }

    @Test
    fun `the time runs from the first set to the last, across exercises`() {
        assertEquals(21, workoutMinutes(listOf(bench.at(0, 3, 6), curl.at(10, 15, 20))))
    }

    @Test
    fun `a long break doesn't count fully`() {
        // 40 seconds, then at most 15 minutes and 40 seconds.
        assertEquals(16, workoutMinutes(listOf(bench.at(0, 300))))
    }

    @Test
    fun `a run logged at its end counts its whole time`() {
        val half = run.copy(sets = listOf(LoggedSet(null, 1800, atMillis = 0)))
        assertEquals(30, workoutMinutes(listOf(half)))
    }

    @Test
    fun `ticked exercises are estimated from the plan`() {
        // Three sets of 40 seconds and 90 seconds of rest.
        assertEquals(7, workoutMinutes(listOf(bench.copy(isDone = true), curl)))
        assertNull(workoutMinutes(listOf(bench, curl)))
    }

    @Test
    fun `calories leave out what the body uses at rest`() {
        val hour = listOf(bench.at(0))
        val mets = mapOf(benchPress.key to 6.0)
        assertEquals(350, workoutCalories(hour, 60, 70.0, mets))
        assertEquals(700, workoutCalories(hour, 60, 140.0, mets))
        assertNull(workoutCalories(listOf(bench), 60, 70.0, mets))
        // The user's own exercises have no value of their own.
        assertEquals(175, workoutCalories(hour, 60, 70.0, emptyMap()))
        assertEquals(0, workoutCalories(hour, 60, 70.0, mapOf(benchPress.key to 0.5)))
    }

    @Test
    fun `a logged day no longer follows its workout`() {
        val saved = SavedDay(today, "w1", "Old", listOf(bench.at(0)), minutes = 30, calories = 99)
        val newer = Workout("w1", "New", listOf(plank.withUsualTarget()), 1)
        val shown = planFor(today, today, saved, emptyList(), listOf(newer))!!
        assertEquals("Old", shown.name)
        assertEquals(30, shown.minutes)
        assertEquals(99, shown.calories)
        assertEquals(listOf(BodyPart.Chest), shown.doneBodyParts)
    }

    @Test
    fun `the best set is the heaviest, then the longest`() {
        val sessions = listOf(
            Session(today, listOf(LoggedSet(5, null, 50.0), LoggedSet(6, null, 50.0))),
            Session(today.minusDays(1), listOf(LoggedSet(20, null, 40.0), LoggedSet(30, null))),
        )
        assertEquals(LoggedSet(6, null, 50.0), sessions.bestSet())
        assertNull(emptyList<Session>().bestSet())
        val holds = listOf(Session(today, listOf(LoggedSet(null, 30), LoggedSet(null, 45))))
        assertEquals(45, holds.bestSet()!!.seconds)
    }

    @Test
    fun `a new best has to beat everything before it`() {
        val earlier = listOf(Session(today, listOf(LoggedSet(10, null, 40.0), LoggedSet(5, null, 50.0))))
        val heavier = LoggedSet(1, null, 52.5)
        assertEquals(heavier, newBest(listOf(LoggedSet(12, null, 45.0), heavier), earlier))
        assertEquals(LoggedSet(6, null, 50.0), newBest(listOf(LoggedSet(6, null, 50.0)), earlier))
        // The same again isn't better, and neither is more with less weight.
        assertNull(newBest(listOf(LoggedSet(5, null, 50.0), LoggedSet(20, null, 45.0)), earlier))
        assertNull(newBest(emptyList(), earlier))
        assertNull(newBest(listOf(heavier), emptyList()))
    }

    @Test
    fun `progress shows weights if there are any, oldest first`() {
        val sessions = listOf(
            Session(today, listOf(LoggedSet(5, null, 50.0), LoggedSet(9, null, 45.0))),
            Session(today.minusDays(3), listOf(LoggedSet(20, null))),
            Session(today.minusDays(7), listOf(LoggedSet(8, null, 40.0))),
        )
        assertEquals(
            ExerciseProgress(ProgressMeasure.Weight, listOf(today.minusDays(7) to 40.0, today to 50.0)),
            sessions.progress(),
        )
        assertEquals(ExerciseProgress(ProgressMeasure.Reps, listOf(today to 20.0)), listOf(sessions[1].copy(date = today)).progress())
        val holds = listOf(Session(today, listOf(LoggedSet(null, 30), LoggedSet(null, 45))))
        assertEquals(ExerciseProgress(ProgressMeasure.Seconds, listOf(today to 45.0)), holds.progress())
    }

    @Test
    fun `a planned workout is timed with its rests`() {
        assertEquals(7, plannedMinutes(listOf(bench.exercise)))
        assertEquals(0, plannedMinutes(emptyList()))
    }

    @Test
    fun `the next set repeats the last one, else last time, else the plan`() {
        val lastTime = Session(today.minusDays(7), listOf(LoggedSet(9, null, 45.0, 1)))
        assertEquals(LoggedSet(10, null, 40.0), bench.at(0).nextSet(lastTime))
        assertEquals(LoggedSet(9, null, 45.0), bench.nextSet(lastTime))
        assertEquals(LoggedSet(8, null), bench.nextSet(null))
        assertEquals(LoggedSet(null, 600), run.nextSet(lastTime))
    }
}
