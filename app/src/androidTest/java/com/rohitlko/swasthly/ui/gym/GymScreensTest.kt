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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.Exercise
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.Session
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.withSet
import com.rohitlko.swasthly.domain.withSetChanged
import com.rohitlko.swasthly.domain.withUsualTarget
import com.rohitlko.swasthly.ui.components.Stepper
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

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
    private var logged = ""
    private var typedMinutes: Int? = null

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
                onLog = { _, key -> logged = key },
                onSetMinutes = { _, minutes -> typedMinutes = minutes },
                onAddRest = {},
                onSkipRest = {}, onRestOver = {},
                onBack = {},
            )
        }
    }

    @Test
    fun exercisesCanBeTicked() {
        showGym()
        compose.onNodeWithText("0 of 2 exercises done").assertIsDisplayed()
        compose.onNodeWithText("Start workout").performClick()
        assertEquals(bench.key, logged)
        compose.onNodeWithContentDescription("Done: Bench Press").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithContentDescription("Done: Bench Press").assertIsOn()
        compose.onNodeWithText("1 of 2 exercises done").assertExists()
        // Goes on with the first one that's left.
        compose.onNodeWithText("Continue workout").performScrollTo().performClick()
        assertEquals(curl.key, logged)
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
        compose.onNodeWithText("kg lifted").assertIsDisplayed()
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
    fun aRestDayLooksForwardToTheNextWorkout() {
        gym = gymState(plan.copy(exercises = emptyList()), plan.copy(date = today.plusDays(2)))
        showGym()
        compose.onNodeWithText("Rest day").assertIsDisplayed()
        compose.onNodeWithText("Next: Chest and biceps on Wednesday").assertIsDisplayed()
    }

    @Test
    fun loggedSetsAndNumbersAreShown() {
        val sets = List(3) { LoggedSet(10, null, 40.0) }
        val exercises = listOf(DayExercise(workout.exercises[0], true, sets), DayExercise(workout.exercises[1], sets = listOf(sets[0], sets[0].copy(reps = 8))))
        gym = gymState(plan.copy(exercises = exercises, minutes = 45, calories = 210))
        showGym()
        // 3 × 10 × 40 and (10 + 8) × 40.
        listOf("45", "minutes", "210", "calories burnt", "1,920", "kg lifted").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("3 × 10 reps at 40 kg").performScrollTo().performClick()
        assertEquals(bench.key, logged)
        compose.onNodeWithText("10, 8 reps at 40 kg").assertExists()
        compose.onNodeWithText("minutes").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Minutes")).performTextReplacement("601")
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Enter 1 to 600 minutes").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Minutes")).performTextReplacement("50")
        compose.onNodeWithText("OK").performClick()
        assertEquals(50, typedMinutes)
        // Another workout would remove the sets, so it asks first.
        compose.onNodeWithText("Change this day").performScrollTo().performClick()
        compose.onNodeWithText("No workout").performClick()
        assertNull(chosen)
        compose.onNodeWithText("Replace").performClick()
        assertEquals(today to null, chosen)
    }

    @Test
    fun setsCanBeLoggedAndChanged() {
        var exercise by mutableStateOf(DayExercise(workout.exercises[0]))
        var next = ""
        val lastTime = Session(today.minusDays(7), List(3) { LoggedSet(10, null, 40.0) })
        compose.setContent {
            SwasthlyTheme {
                LogContent(
                    state = gymState(plan.copy(exercises = listOf(exercise, DayExercise(workout.exercises[1])))),
                    date = today,
                    exerciseKey = bench.key,
                    sessions = listOf(lastTime),
                    units = Units.Metric,
                    onLog = { exercise = exercise.withSet(it) },
                    onChange = { index, set -> exercise = exercise.withSetChanged(index, set) },
                    onAddRest = {},
                    onSkipRest = {}, onRestOver = {},
                    onOpenExercise = {},
                    onNext = { next = it },
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Last time (21 Dec), set 1: 10 reps at 40 kg").assertExists()
        compose.onNodeWithText("Best: 10 reps at 40 kg").assertExists()
        compose.onNodeWithText("Set 1 of 3").assertExists()
        compose.onNodeWithContentDescription("Set 2: open").assertExists()
        compose.onNodeWithText("More than last time").assertDoesNotExist()
        compose.onNodeWithContentDescription("More: Weight (kg)").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Less: Reps").performScrollTo().performClick()
        compose.onNodeWithText("More than last time").assertExists()
        compose.onNodeWithText("Done").performScrollTo().performClick()
        assertEquals(LoggedSet(9, null, 42.5), exercise.sets.single())
        compose.onNodeWithText("New best: 9 reps at 42.5 kg").assertExists()
        // The next set starts from the last one.
        repeat(2) { compose.onNodeWithText("Done").performScrollTo().performClick() }
        compose.onNodeWithText("Exercise done!").assertExists()
        compose.onNodeWithText("Next: Barbell Curl").performScrollTo().performClick()
        assertEquals(curl.key, next)
        compose.onNodeWithContentDescription("Set 1: 9 reps at 42.5 kg").performScrollTo().performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(2, exercise.sets.size)
    }

    @Test
    fun holdingAStepButtonKeepsCounting() {
        var value by mutableStateOf("10")
        compose.setContent { SwasthlyTheme { Stepper("Reps", value, 1.0, 0.0) { value = it } } }
        val more = compose.onNodeWithContentDescription("More: Reps")
        more.performClick()
        assertEquals("11", value)
        compose.mainClock.autoAdvance = false
        more.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        val held = value.toInt()
        assertTrue("Only reached $held", held > 14)
        more.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(1_000)
        // Letting go doesn't count once more.
        assertEquals("$held", value)
    }

    @Test
    fun theHistoryHasAChart() {
        val sessions = List(3) { Session(today.minusDays(7L * (it + 1)), listOf(LoggedSet(10, null, 50.0 - 5 * it))) }
        compose.setContent {
            SwasthlyTheme { ExerciseContent(ExerciseState(false, bench), sessions, Units.Metric, { _, _, _ -> }, {}, {}) }
        }
        compose.onNodeWithContentDescription("Heaviest weight per workout: from 40 kg on 7 Dec to 50 kg on 21 Dec")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theRestCountsDownAndEnds() {
        var rest by mutableStateOf<Rest?>(Rest(System.currentTimeMillis() + 60_000, 60))
        var added = 0
        compose.setContent { SwasthlyTheme { RestBar(rest, { added = it }, { rest = null }) { rest = null } } }
        compose.onNodeWithContentDescription("Rest: ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("+15 s").performClick()
        assertEquals(15, added)
        compose.runOnIdle { rest = Rest(System.currentTimeMillis() + 500, 60) }
        compose.waitUntil(5_000) { rest == null }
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
            SwasthlyTheme { ExerciseContent(ExerciseState(false, bench), emptyList(), Units.Metric, { _, _, _ -> }, {}, {}) }
        }
        compose.onNodeWithText("Pectoralis major").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lie down.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exercise data by RepDB (repdb.co)").performScrollTo().assertIsDisplayed()
    }
}
