package com.rohitlko.swasthly.ui.gym

import androidx.lifecycle.SavedStateHandle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.gym.FakeExerciseLibrary
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.gym.ReadyPlan
import com.rohitlko.swasthly.data.gym.barbellCurl
import com.rohitlko.swasthly.data.gym.benchPress
import com.rohitlko.swasthly.data.gym.chestDay
import com.rohitlko.swasthly.data.gym.coreDay
import com.rohitlko.swasthly.data.gym.plank
import com.rohitlko.swasthly.data.gym.running
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.withUsualTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GymViewModelsTest {

    /** A Monday. */
    private val today = LocalDate.of(2026, 12, 28)
    private val clock = TestClock(Instant.parse("2026-12-28T10:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val repository = FakeGymRepository()
    private val library = FakeExerciseLibrary()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.gym(): GymViewModel {
        val viewModel = GymViewModel(auth, repository, library, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.plan(): PlanViewModel {
        val viewModel = PlanViewModel(auth, repository, library, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun <T> TestScope.after(viewModel: T, action: T.() -> Unit): T {
        viewModel.action()
        runCurrent()
        return viewModel
    }

    private fun planMondays() {
        repository.workouts.value = listOf(chestDay, coreDay)
        repository.schedule.value = listOf(WeekPlan(today.minusWeeks(1), mapOf(MONDAY to "w1")))
    }

    @Test
    fun `ticking exercises fills in the day`() = runTest {
        planMondays()
        val gym = gym()
        assertEquals("Chest and biceps", gym.state.value.selectedPlan!!.name)
        after(gym) { setDone(today, 0, true) }
        assertEquals(1, gym.state.value.selectedPlan!!.doneCount)
        assertEquals(listOf(BodyPart.Chest), gym.state.value.selectedPlan!!.doneBodyParts)
        after(gym) { setAllDone(today) }
        assertTrue(gym.state.value.selectedPlan!!.isComplete)
        after(gym) { setDone(today, 0, false) }
        assertEquals(1, gym.state.value.selectedPlan!!.doneCount)
    }

    @Test
    fun `past days can be ticked, coming days can't`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { setAllDone(today.minusWeeks(1)) }
        assertEquals(today.minusWeeks(1), repository.days.value!!.single().date)
        after(gym) { select(today.plusWeeks(1)) }
        after(gym) { setAllDone(today.plusWeeks(1)) }
        assertEquals(1, repository.days.value!!.size)
    }

    @Test
    fun `one date can have another workout, a rest day, or follow the plan again`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { chooseWorkout(today, coreDay) }
        assertEquals("Core", gym.state.value.selectedPlan!!.name)
        after(gym) { chooseWorkout(today, null) }
        assertTrue(gym.state.value.selectedPlan!!.isRest)
        after(gym) { followWeeklyPlan(today) }
        assertEquals("Chest and biceps", gym.state.value.selectedPlan!!.name)
        assertFalse(gym.state.value.selectedPlan!!.isSaved)
    }

    @Test
    fun `other months load their own days`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { setAllDone(today) }
        after(gym) { select(LocalDate.of(2027, 2, 1)) }
        assertEquals("Chest and biceps", gym.state.value.selectedPlan!!.name)
        assertNull(gym.state.value.plans[today])
        after(gym) { select(today) }
        assertTrue(gym.state.value.selectedPlan!!.isComplete)
    }

    @Test
    fun `a new day moves the screen along, unless another date is open`() = runTest {
        planMondays()
        val gym = gym()
        clock.now = Instant.parse("2026-12-29T00:01:00Z")
        after(gym) { refreshDay() }
        assertEquals(today.plusDays(1), gym.state.value.selected)
        after(gym) { select(today) }
        clock.now = Instant.parse("2026-12-30T00:01:00Z")
        after(gym) { refreshDay() }
        assertEquals(today, gym.state.value.selected)
        assertEquals(today.plusDays(2), gym.state.value.today)
    }

    @Test
    fun `problems are shown`() = runTest {
        planMondays()
        val gym = gym()
        repository.accepts = false
        after(gym) { setDone(today, 0, true) }
        assertEquals(R.string.error_save, gym.state.value.error)
        repository.workouts.value = null
        runCurrent()
        assertTrue(gym.state.value.hasFailed)
    }

    @Test
    fun `the week can be planned day by day`() = runTest {
        repository.workouts.value = listOf(chestDay, coreDay)
        val plan = plan()
        after(plan) { setDay(MONDAY, chestDay) }
        after(plan) { setDay(TUESDAY, coreDay) }
        assertEquals(mapOf(MONDAY to chestDay, TUESDAY to coreDay), plan.state.value.week)
        after(plan) { setDay(MONDAY, null) }
        assertEquals(mapOf(TUESDAY to coreDay), plan.state.value.week)
        assertEquals(1, repository.schedule.value!!.size)
    }

    @Test
    fun `a ready-made plan adds its workouts once and keeps the user's changes`() = runTest {
        val plan = plan()
        after(plan) { use(ReadyPlan.PushPullLegs) }
        assertEquals(6, plan.state.value.week.size)
        // The small test library has something for each of the three.
        val push = repository.workouts.value!!.first { it.name == "Push" }
        assertEquals(3, repository.workouts.value!!.size)
        repository.saveWorkouts("me", listOf(push.copy(name = "My push")))
        after(plan) { use(ReadyPlan.PushPullLegs) }
        assertEquals("My push", plan.state.value.week[MONDAY]!!.name)
        assertTrue(plan.state.value.ready.none { it.id == push.id })
    }

    @Test
    fun `a deleted workout leaves a rest day`() = runTest {
        planMondays()
        val plan = plan()
        repository.deleteWorkout("me", "w1")
        runCurrent()
        assertEquals(emptyMap<DayOfWeek, Any>(), plan.state.value.week)
        after(plan) { setDay(TUESDAY, coreDay) }
        assertEquals(mapOf(TUESDAY to "w2"), repository.schedule.value!!.last().workoutIds)
    }

    private fun TestScope.editor(id: String? = null): WorkoutEditorViewModel {
        val handle = SavedStateHandle(mapOf(ARG_WORKOUT to id))
        return WorkoutEditorViewModel(handle, auth, repository, library, clock).also { runCurrent() }
    }

    @Test
    fun `a workout can be built from exercises`() = runTest {
        val editor = editor()
        after(editor) { save() }
        assertEquals(R.string.my_food_error_name, editor.state.nameError)
        assertEquals(R.string.gym_error_no_exercises, editor.state.exercisesError)
        after(editor) {
            onNameChange(" Monday ")
            toggle(benchPress)
            toggle(barbellCurl)
            toggle(plank)
            toggle(plank)
            move(1, -1)
            move(0, -1)
            update(0, state.exercises[0].copy(sets = 5))
            save()
        }
        assertTrue(editor.state.isDone)
        val saved = repository.workouts.value!!.single()
        assertEquals("Monday", saved.name)
        assertEquals(listOf(barbellCurl.key, benchPress.key), saved.exercises.map { it.exerciseKey })
        assertEquals(5, saved.exercises[0].sets)
    }

    @Test
    fun `a copy leaves the first workout alone`() = runTest {
        repository.workouts.value = listOf(chestDay)
        val editor = editor("w1")
        assertEquals("Chest and biceps", editor.state.name)
        after(editor) {
            makeCopy("Copy")
            remove(0)
            save()
        }
        val (first, copy) = repository.workouts.value!!
        assertEquals(chestDay, first)
        assertEquals(1, copy.exercises.size)
    }

    @Test
    fun `a missing workout shows an error and a refused save can be repeated`() = runTest {
        assertTrue(editor("gone").state.hasFailed)
        repository.workouts.value = listOf(chestDay)
        val editor = editor("w1")
        repository.accepts = false
        after(editor) { delete() }
        assertEquals(R.string.error_save, editor.state.saveError)
        repository.accepts = true
        after(editor) { delete() }
        assertTrue(editor.state.isDone)
        assertEquals(0, repository.workouts.value!!.size)
    }

    @Test
    fun `targets are checked`() {
        val bench = benchPress.withUsualTarget()
        val input = bench.toInput(Units.Metric)
        assertEquals(bench, bench.withInput(input, Units.Metric))
        assertEquals(10..10, bench.withInput(input.copy(repsFrom = "10", repsTo = ""), Units.Metric)!!.reps)
        assertEquals(42.5, bench.withInput(input.copy(weight = "42,5"), Units.Metric)!!.weightKg!!, 0.0)
        assertEquals(45.36, bench.withInput(input.copy(weight = "100"), Units.Imperial)!!.weightKg!!, 0.01)
        assertNull(bench.withInput(input.copy(rest = ""), Units.Metric)!!.restSeconds)
        listOf(
            input.copy(sets = "0"), input.copy(sets = ""), input.copy(sets = "2.5"),
            input.copy(repsFrom = "12", repsTo = "8"), input.copy(repsFrom = "101", repsTo = ""),
            input.copy(weight = "-5"), input.copy(weight = "heavy"), input.copy(rest = "1000"),
        ).forEach { assertNull(it.toString(), bench.withInput(it, Units.Metric)) }
        val run = running.withUsualTarget()
        assertEquals("10", run.toInput(Units.Metric).time)
        assertEquals(1500, run.withInput(run.toInput(Units.Metric).copy(time = "25"), Units.Metric)!!.seconds)
        val hold = plank.withUsualTarget()
        assertEquals(45, hold.withInput(hold.toInput(Units.Metric).copy(time = "45"), Units.Metric)!!.seconds)
    }

    @Test
    fun `an unchanged weight in pounds stays exact`() {
        val bench = benchPress.withUsualTarget().copy(weightKg = 42.5)
        assertEquals(bench, bench.withInput(bench.toInput(Units.Imperial), Units.Imperial))
    }

    @Test
    fun `own exercises can be added, found, changed and deleted`() = runTest {
        val exercises = ExercisesViewModel(auth, repository, library, clock)
        runCurrent()
        assertEquals(4, exercises.state.results.size)
        after(exercises) { addOwn(" Sled push ", BodyPart.Legs, false) }
        assertEquals("Sled push", exercises.state.results.first().name)
        after(exercises) {
            toggle(BodyPart.Legs)
            toggle(BodyPart.Chest)
        }
        assertEquals(listOf("Sled push", benchPress.name), exercises.state.results.map { it.name })
        val key = exercises.state.results.first().key

        val details = ExerciseViewModel(SavedStateHandle(mapOf(ARG_EXERCISE to key)), auth, repository, library, clock)
        runCurrent()
        assertTrue(details.state.isOwn)
        after(details) { change("Sled pull", BodyPart.Back, true) }
        assertEquals("Sled pull", repository.own.value!!.single().name)
        after(details) { delete() }
        assertTrue(details.state.isDeleted)
        assertEquals(listOf(benchPress), exercises.state.results)
    }
}
