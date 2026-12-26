package com.rohitlko.swasthly.data.gym

import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.withUsualTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class GymDataTest {

    private val day = LocalDate.of(2026, 12, 28)
    private val library = listOf(barbellCurl, benchPress, plank, running)

    @Test
    fun `workouts survive saving and loading`() {
        val heavy = benchPress.withUsualTarget().copy(weightKg = 42.5, restSeconds = null)
        val workout = chestDay.copy(exercises = listOf(heavy, plank.withUsualTarget()))
        assertEquals(workout, workout.toFields().toWorkout("w1"))
    }

    @Test
    fun `days survive saving and loading`() {
        val saved = SavedDay(
            day, "w1", "Core",
            listOf(
                DayExercise(plank.withUsualTarget(), isDone = true, listOf(LoggedSet(null, 45, atMillis = 5))),
                DayExercise(benchPress.withUsualTarget(), sets = listOf(LoggedSet(10, null, 42.5))),
            ),
            minutes = 45, calories = 210,
        )
        assertEquals(saved, saved.toFields().toSavedDay())
        val rest = SavedDay(day, null, "", emptyList())
        assertEquals(rest, rest.toFields().toSavedDay())
    }

    @Test
    fun `the schedule survives saving and loading`() {
        val schedule = listOf(WeekPlan(day, mapOf(DayOfWeek.MONDAY to "w1", DayOfWeek.SUNDAY to "w2")))
        assertEquals(schedule, schedule.toFields().toSchedule())
        assertEquals(emptyList<WeekPlan>(), emptyMap<String, Any>().toSchedule())
    }

    @Test
    fun `broken data is skipped instead of crashing`() {
        assertNull(mapOf("name" to "No date").toWorkout("x"))
        assertNull(mapOf("day" to "someday").toSavedDay())
        val broken = chestDay.toFields() + ("exercises" to listOf("text", mapOf("name" to "Half")))
        assertEquals(0, broken.toWorkout("x")!!.exercises.size)
        val badDay = mapOf("plans" to listOf(mapOf("from" to "2026-12-28", "days" to mapOf("9" to "w1"))))
        assertEquals(emptyMap<DayOfWeek, String>(), badDay.toSchedule().single().workoutIds)
    }

    @Test
    fun `search finds names, other names and muscles`() {
        assertEquals(listOf(benchPress), library.matching("flat bench", emptySet(), null))
        assertEquals(listOf(benchPress), library.matching("pectoralis", emptySet(), null))
        assertEquals(listOf(barbellCurl), library.matching("biceps", emptySet(), null))
    }

    @Test
    fun `filters can combine body parts`() {
        val both = setOf(BodyPart.Chest, BodyPart.Biceps)
        assertEquals(listOf(barbellCurl, benchPress), library.matching("", both, null))
        assertEquals(emptyList<Any>(), library.matching("", both, Equipment.Cable))
        assertEquals(library, library.matching(" ", emptySet(), null))
    }

    @Test
    fun `the downloaded exercises fit every ready-made plan`() {
        val real = realLibrary()
        assumeTrue("Run tools/get_exercises.py first", real != null)
        assertTrue(real!!.size > 700)
        assertEquals(real.size, real.distinctBy { it.key }.size)
        assertTrue(real.all { it.pictures.isNotEmpty() && it.met != null })
        val ready = readyWorkouts(real, 0)
        assertEquals(14, ready.size)
        ready.forEach { workout -> assertTrue(workout.name, workout.exercises.size >= 4) }
        // Nothing was skipped because of a mistyped id.
        assertEquals(78, ready.sumOf { it.exercises.size })
        val ids = ready.map { it.id }
        ReadyPlan.entries.forEach { assertTrue(it.name, ids.containsAll(it.workoutIds.values)) }
        assertEquals(listOf(BodyPart.Chest, BodyPart.Biceps), ready.first().exercises.map { it.bodyPart }.distinct())
        mapOf(
            "bench press" to "bench-press", "squat" to "squat", "row" to "seated-cable-row",
            "curl" to "barbell-curl", "deadlift" to "romanian-deadlift", "plank" to "plank",
        ).forEach { (query, id) ->
            assertEquals(query, "repdb:$id", real.matching(query, emptySet(), null).first().key)
        }
        assertEquals("repdb:bench-press", real.matching("", setOf(BodyPart.Chest), null).first().key)
    }
}
