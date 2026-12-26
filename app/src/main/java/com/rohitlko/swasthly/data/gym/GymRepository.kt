package com.rohitlko.swasthly.data.gym

import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.Workout
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

// The security rules use the same limits.
const val MAX_GYM_NAME = 60
const val MAX_WORKOUT_EXERCISES = 30

/** How far back an exercise's history goes. Keeps the number of Firestore reads small. */
const val HISTORY_DAYS = 90

/**
 * Observed values are null if they couldn't be loaded. Functions that change something return
 * false if the server refused.
 */
interface GymRepository {
    /** Oldest first. */
    fun observeWorkouts(userId: String): Flow<List<Workout>?>

    /** Adds the workouts, or replaces the ones with the same ids. */
    suspend fun saveWorkouts(userId: String, workouts: List<Workout>): Boolean

    suspend fun deleteWorkout(userId: String, workoutId: String): Boolean

    /** Empty if the user hasn't planned anything yet. */
    fun observeSchedule(userId: String): Flow<List<WeekPlan>?>

    suspend fun saveSchedule(userId: String, schedule: List<WeekPlan>): Boolean

    /** The saved days in this period, both ends included. */
    fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<SavedDay>?>

    /** The latest saved days until [until], newest first. */
    fun observeRecentDays(userId: String, until: LocalDate): Flow<List<SavedDay>?>

    suspend fun saveDay(userId: String, day: SavedDay): Boolean

    /** The date follows the weekly plan again. */
    suspend fun deleteDay(userId: String, date: LocalDate): Boolean

    /** Oldest first. */
    fun observeOwnExercises(userId: String): Flow<List<Exercise>?>

    /** Adds the exercise if its key has no id yet. */
    suspend fun saveOwnExercise(userId: String, exercise: Exercise, createdAtMillis: Long): Boolean

    suspend fun deleteOwnExercise(userId: String, key: String): Boolean
}
