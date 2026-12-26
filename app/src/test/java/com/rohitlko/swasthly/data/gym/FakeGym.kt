package com.rohitlko.swasthly.data.gym

import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.withUsualTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.LocalDate

val benchPress = Exercise(
    "repdb:bench-press", "Barbell Bench Press", BodyPart.Chest, Equipment.Barbell,
    muscles = listOf("pectoralis major"), otherNames = listOf("flat bench"), pictures = listOf("a", "b"), met = 6.0,
)
val barbellCurl = Exercise("repdb:barbell-curl", "Barbell Curl", BodyPart.Biceps, Equipment.Barbell)
val plank = Exercise("repdb:plank", "Plank", BodyPart.Core, Equipment.None, isTimed = true)
val running = Exercise("repdb:running", "Running", BodyPart.Cardio, Equipment.None, isTimed = true)

val chestDay = Workout("w1", "Chest and biceps", listOf(benchPress, barbellCurl).map { it.withUsualTarget() }, 1)
val coreDay = Workout("w2", "Core", listOf(plank.withUsualTarget()), 2)

/** Every exercise the ready-made plans use, or null if the exercise files weren't downloaded. */
fun realLibrary(): List<Exercise>? =
    File("src/main/assets/exercises/exercises.json").takeIf { it.exists() }?.let { readExercises(it.readText()) }

class FakeExerciseLibrary(
    private val exercises: List<Exercise> = listOf(barbellCurl, benchPress, plank, running),
) : ExerciseLibrary {
    override suspend fun all() = exercises
}

/** Behaves like the real one: changes show up in what's observed. */
class FakeGymRepository : GymRepository {
    val workouts = MutableStateFlow<List<Workout>?>(emptyList())
    val schedule = MutableStateFlow<List<WeekPlan>?>(emptyList())
    val days = MutableStateFlow<List<SavedDay>?>(emptyList())
    val own = MutableStateFlow<List<Exercise>?>(emptyList())
    var accepts = true
    private var nextId = 1

    private fun change(action: () -> Unit): Boolean {
        if (accepts) action()
        return accepts
    }

    override fun observeWorkouts(userId: String): Flow<List<Workout>?> = workouts

    override suspend fun saveWorkouts(userId: String, workouts: List<Workout>) = change {
        val saved = workouts.map { if (it.id.isEmpty()) it.copy(id = "new${nextId++}") else it }
        val ids = saved.map { it.id }
        this.workouts.value = this.workouts.value.orEmpty().filter { it.id !in ids } + saved
    }

    override suspend fun deleteWorkout(userId: String, workoutId: String) = change {
        workouts.value = workouts.value?.filter { it.id != workoutId }
    }

    override fun observeSchedule(userId: String): Flow<List<WeekPlan>?> = schedule

    override suspend fun saveSchedule(userId: String, schedule: List<WeekPlan>) = change {
        this.schedule.value = schedule
    }

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate) =
        days.map { days -> days?.filter { it.date in from..to } }

    override fun observeRecentDays(userId: String, until: LocalDate) =
        days.map { days -> days?.filter { it.date <= until }?.sortedByDescending { it.date }?.take(HISTORY_DAYS) }

    override suspend fun saveDay(userId: String, day: SavedDay) = change {
        days.value = days.value.orEmpty().filter { it.date != day.date } + day
    }

    override suspend fun deleteDay(userId: String, date: LocalDate) = change {
        days.value = days.value?.filter { it.date != date }
    }

    override fun observeOwnExercises(userId: String): Flow<List<Exercise>?> = own

    override suspend fun saveOwnExercise(userId: String, exercise: Exercise, createdAtMillis: Long) = change {
        val saved = if (exercise.key == OWN_PREFIX) exercise.copy(key = OWN_PREFIX + nextId++) else exercise
        own.value = own.value.orEmpty().filter { it.key != saved.key } + saved
    }

    override suspend fun deleteOwnExercise(userId: String, key: String) = change {
        own.value = own.value?.filter { it.key != key }
    }
}
