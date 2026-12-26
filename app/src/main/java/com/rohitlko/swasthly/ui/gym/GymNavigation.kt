package com.rohitlko.swasthly.ui.gym

import android.net.Uri
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rohitlko.swasthly.data.profile.Units
import java.time.LocalDate

const val GYM = "gym"
internal const val ARG_WORKOUT = "workout"
internal const val ARG_EXERCISE = "exercise"
private const val PLAN = "gym_plan"
private const val WORKOUT_EDITOR = "gym_workout?$ARG_WORKOUT={$ARG_WORKOUT}"
private const val EXERCISES = "gym_exercises"
private const val PICK_EXERCISES = "gym_pick_exercises"
internal const val ARG_DATE = "date"
private const val LOG = "gym_log/{$ARG_DATE}/{$ARG_EXERCISE}"
private const val EXERCISE = "gym_exercise/{$ARG_EXERCISE}"

private fun NavController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavController.openExercise(key: String) = open("gym_exercise/${Uri.encode(key)}")

private fun NavController.openLog(date: LocalDate, key: String) = open("gym_log/$date/${Uri.encode(key)}")

private fun NavController.close(route: String) {
    popBackStack(route, inclusive = true)
}

fun NavGraphBuilder.gymScreens(navController: NavController, units: Units) {
    composable(GYM) {
        GymScreen(
            units = units,
            onOpenPlan = { navController.open(PLAN) },
            onOpenExercises = { navController.open(EXERCISES) },
            onOpenExercise = navController::openExercise,
            onLog = navController::openLog,
            onBack = { navController.close(GYM) },
        )
    }
    composable(LOG) { screen ->
        // Shares the open calendar underneath, so both show the same day and rest timer.
        val owner = remember(screen) { navController.getBackStackEntry(GYM) }
        LogScreen(
            date = LocalDate.parse(screen.arguments?.getString(ARG_DATE)),
            exerciseKey = screen.arguments?.getString(ARG_EXERCISE).orEmpty(),
            units = units,
            onOpenExercise = navController::openExercise,
            onNext = { date, key ->
                navController.close(LOG)
                navController.openLog(date, key)
            },
            onBack = { navController.close(LOG) },
            viewModel = hiltViewModel(owner),
        )
    }
    composable(PLAN) {
        PlanScreen(
            onOpenWorkout = { id ->
                navController.open(if (id == null) "gym_workout" else "gym_workout?$ARG_WORKOUT=${Uri.encode(id)}")
            },
            onBack = { navController.close(PLAN) },
        )
    }
    composable(
        WORKOUT_EDITOR,
        listOf(
            navArgument(ARG_WORKOUT) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) {
        WorkoutEditorScreen(
            units = units,
            onAddExercises = { navController.open(PICK_EXERCISES) },
            onClose = { navController.close(WORKOUT_EDITOR) },
            viewModel = hiltViewModel(),
        )
    }
    composable(EXERCISES) {
        ExercisesScreen(
            picking = null,
            onOpen = navController::openExercise,
            onBack = { navController.close(EXERCISES) },
        )
    }
    composable(PICK_EXERCISES) { screen ->
        // The workout waiting underneath gets the chosen exercises.
        val owner = remember(screen) { navController.getBackStackEntry(WORKOUT_EDITOR) }
        val editor: WorkoutEditorViewModel = hiltViewModel(owner)
        val workout = editor.state
        ExercisesScreen(
            picking = ExercisePicking(
                chosen = workout.exercises.map { it.exerciseKey }.toSet(),
                canAddMore = !workout.isFull,
                onToggle = editor::toggle,
            ),
            onOpen = navController::openExercise,
            onBack = { navController.close(PICK_EXERCISES) },
        )
    }
    composable(EXERCISE) {
        ExerciseScreen(units, onBack = { navController.close(EXERCISE) })
    }
}
