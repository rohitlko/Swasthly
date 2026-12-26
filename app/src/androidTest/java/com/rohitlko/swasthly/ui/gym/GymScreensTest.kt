package com.rohitlko.swasthly.ui.gym

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.withUsualTarget
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Needs the device set to US English. */
class GymScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 28)
    private val bench = Exercise(
        "repdb:bench-press", "Bench Press", BodyPart.Chest, Equipment.Barbell,
        muscles = listOf("pectoralis major"), steps = listOf("Lie down."), tips = listOf("Go slowly."),
        pictures = listOf("exercises/bench-press-start.webp", "exercises/bench-press-peak.webp"),
    )
    private val curl = Exercise("repdb:barbell-curl", "Barbell Curl", BodyPart.Biceps, Equipment.Barbell)
    private val workout = Workout("w1", "Chest and biceps", listOf(bench, curl).map { it.withUsualTarget() }, 1)
    private val plan = DayPlan(today, "w1", workout.name, workout.exercises.map { DayExercise(it) }, false)

    private fun gymState(vararg plans: DayPlan) = GymState(
        today = today,
        isLoading = false,
        plans = plans.associateBy { it.date },
        workouts = listOf(workout),
        pictures = mapOf(bench.key to bench.pictures),
    )

    private var gym by mutableStateOf(gymState(plan))
    private var view by mutableStateOf(GymView.Day)
    private var chosen: Pair<LocalDate, Workout?>? = null

    private fun showGym() = compose.setContent {
        SwasthlyTheme {
            GymContent(
                state = gym,
                view = view,
                units = Units.Metric,
                onViewChange = { view = it },
                onSelect = { gym = gym.copy(selected = it) },
                onSetDone = { date, index, isDone ->
                    val old = gym.plans.getValue(date)
                    val exercises = old.exercises.mapIndexed { i, e -> if (i == index) e.copy(isDone = isDone) else e }
                    gym = gym.copy(plans = gym.plans + (date to old.copy(exercises = exercises)))
                },
                onAllDone = {},
                onChooseWorkout = { date, workout -> chosen = date to workout },
                onFollowPlan = {},
                onOpenPlan = {},
                onOpenExercises = {},
                onOpenExercise = {},
                onBack = {},
            )
        }
    }

    @Test
    fun exercisesCanBeTicked() {
        showGym()
        compose.onNodeWithText("0 of 2 exercises done").assertIsDisplayed()
        compose.onNodeWithContentDescription("Done: Bench Press").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithContentDescription("Done: Bench Press").assertIsOn()
        compose.onNodeWithText("1 of 2 exercises done").assertExists()
        compose.onNodeWithContentDescription("Done: Barbell Curl").performScrollTo().performClick()
        compose.onNodeWithText("Workout complete. Well done!").assertExists()
    }

    @Test
    fun monthShowsBodyPartsOfATappedDate() {
        gym = gymState(plan, plan.copy(date = today.minusDays(7), exercises = plan.exercises.map { it.copy(isDone = true) }))
        view = GymView.Month
        showGym()
        compose.onNodeWithText("December 2026").assertIsDisplayed()
        compose.onNodeWithContentDescription("Monday, 21 December. Done: Chest, Biceps").performClick()
        compose.onNodeWithText("Monday, 21 December").assertExists()
        compose.onNodeWithText("Workout complete. Well done!").assertExists()
        compose.onNodeWithContentDescription("Wednesday, 23 December").performClick()
        compose.onNodeWithText("Nothing planned").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun weekOpensADay() {
        view = GymView.Week
        showGym()
        compose.onNodeWithText("28 Dec – 3 Jan").assertIsDisplayed()
        compose.onNodeWithText("Chest and biceps").performClick()
        assertEquals(GymView.Day, view)
    }

    @Test
    fun anotherWorkoutCanBeChosenForADate() {
        gym = gymState()
        showGym()
        compose.onNodeWithText("Choose a workout for this day").performScrollTo().performClick()
        compose.onNodeWithText("Chest and biceps").performClick()
        assertEquals(today to workout, chosen)
    }

    @Test
    fun aReadyPlanAsksBeforeReplacingTheWeek() {
        var used: ReadyPlan? = null
        var week by mutableStateOf(mapOf(DayOfWeek.MONDAY to workout))
        compose.setContent {
            SwasthlyTheme {
                PlanContent(PlanState(false, week = week, workouts = listOf(workout)), { _, _ -> }, { used = it }, {}, {}, {})
            }
        }
        compose.onNodeWithContentDescription("Use Full body").performScrollTo().performClick()
        assertNull(used)
        compose.onNodeWithText("Replace").performClick()
        assertEquals(ReadyPlan.FullBody, used)
        week = emptyMap()
        compose.onNodeWithContentDescription("Use Push, pull, legs").performScrollTo().performClick()
        assertEquals(ReadyPlan.PushPullLegs, used)
    }

    @Test
    fun setsAndRepsCanBeChanged() {
        var state by mutableStateOf(WorkoutEditorState(name = "Monday", exercises = workout.exercises))
        compose.setContent {
            SwasthlyTheme {
                WorkoutEditorContent(
                    state = state,
                    units = Units.Metric,
                    onNameChange = {},
                    onAddExercises = {},
                    onUpdate = { i, new -> state = state.copy(exercises = state.exercises.toMutableList().also { it[i] = new }) },
                    onMove = { _, _ -> },
                    onRemove = { i -> state = state.copy(exercises = state.exercises.filterIndexed { index, _ -> index != i }) },
                    onCopy = {},
                    onSave = {},
                    onDelete = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Bench Press").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Sets")).performTextReplacement("0")
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Please check the numbers. Use 1 to 20 sets and up to 100 reps.").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Sets")).performTextReplacement("5")
        compose.onNode(hasSetTextAction() and hasText("Weight in kg (optional)")).performTextInput("42.5")
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("5 sets × 8–12 reps · 42.5 kg").assertExists()
        compose.onNodeWithContentDescription("Remove Barbell Curl").performScrollTo().performClick()
        assertEquals(1, state.exercises.size)
    }

    @Test
    fun exercisesCanBePickedAndOwnOnesAdded() {
        var picked by mutableStateOf(emptySet<String>())
        var own = ""
        compose.setContent {
            SwasthlyTheme {
                ExercisesContent(
                    state = ExercisesState(isLoading = false, results = listOf(bench, curl)),
                    picking = ExercisePicking(picked, true) { picked = picked + it.key },
                    onQueryChange = {},
                    onToggleBodyPart = {},
                    onEquipmentChange = {},
                    onAddOwn = { name, part, isTimed -> own = "$name $part $isTimed" },
                    onOpen = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Exercise data by RepDB (repdb.co)").assertIsDisplayed()
        compose.onNodeWithContentDescription("Add Bench Press").assertIsOff().performClick()
        compose.onNodeWithContentDescription("Add Bench Press").assertIsOn()
        compose.onNodeWithText("Done (1 chosen)").assertIsDisplayed()
        compose.onNodeWithText("Your own exercise").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Choose a body part").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("Sled push")
        compose.onNode(hasText("Glutes") and hasAnyAncestor(isDialog()))
            .performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        assertEquals("Sled push Glutes false", own)
    }

    @Test
    fun anExerciseShowsHowToDoIt() {
        compose.setContent {
            SwasthlyTheme { ExerciseContent(ExerciseState(false, bench), { _, _, _ -> }, {}, {}) }
        }
        compose.onNodeWithText("Pectoralis major").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lie down.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exercise data by RepDB (repdb.co)").performScrollTo().assertIsDisplayed()
    }
}
