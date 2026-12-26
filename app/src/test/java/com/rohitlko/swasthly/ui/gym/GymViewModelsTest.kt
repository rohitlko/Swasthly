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
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeekPlan
import com.rohitlko.swasthly.domain.withUsualTarget
import com.rohitlko.swasthly.reminders.RestAlert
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
    private val profiles = FakeProfileRepository().apply { status.tryEmit(ProfileStatus.Found(testProfile)) }

    /** When the phone will signal, or null. */
    private var signalsAt: Long? = null
    private val restAlert = object : RestAlert {
        override fun set(endsAtMillis: Long?) {
            signalsAt = endsAtMillis
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.gym(): GymViewModel {
        val viewModel = GymViewModel(auth, repository, library, profiles, restAlert, clock)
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

    private val set = LoggedSet(10, null, 40.0)

    @Test
    fun `logged sets are timed, start a rest and tick the exercise`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { logSet(today, benchPress.key, set) }
        val rest = gym.state.value.rest!!
        assertEquals(90, rest.seconds)
        assertEquals(clock.millis() + 90_000, rest.endsAtMillis)
        assertEquals(rest.endsAtMillis, signalsAt)
        after(gym) { addRest(15) }
        assertEquals(clock.millis() + 105_000, gym.state.value.rest!!.endsAtMillis)
        assertEquals(clock.millis() + 105_000, signalsAt)
        after(gym) { skipRest() }
        assertNull(gym.state.value.rest)
        assertNull(signalsAt)
        repeat(2) {
            clock.now = clock.now.plusSeconds(120)
            after(gym) { logSet(today, benchPress.key, set) }
        }
        val plan = gym.state.value.selectedPlan!!
        assertEquals(1, plan.doneCount)
        assertEquals(clock.millis(), plan.exercises[0].sets.last().atMillis)
        // 280 seconds, 5 times the energy at rest, 70 kg.
        assertEquals(27, repository.days.value!!.single().calories)
    }

    @Test
    fun `no rest after the last set of the workout or for past days`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { setDone(today, 1, true) }
        repeat(3) { after(gym) { logSet(today, benchPress.key, set) } }
        assertNull(gym.state.value.rest)
        assertTrue(gym.state.value.selectedPlan!!.isComplete)
        val lastWeek = today.minusWeeks(1)
        after(gym) { logSet(lastWeek, benchPress.key, set) }
        assertNull(gym.state.value.rest)
        assertNull(gym.state.value.plans[lastWeek]!!.exercises[0].sets.single().atMillis)
    }

    @Test
    fun `a workout can go on after midnight`() = runTest {
        planMondays()
        val gym = gym()
        clock.now = Instant.parse("2026-12-29T00:30:00Z")
        after(gym) { logSet(today, benchPress.key, set) }
        assertEquals(today, gym.state.value.selected)
        assertEquals(clock.millis(), gym.state.value.plans[today]!!.exercises[0].sets.single().atMillis)
    }

    @Test
    fun `sets can be changed and removed`() = runTest {
        planMondays()
        val gym = gym()
        repeat(3) { after(gym) { logSet(today, benchPress.key, set) } }
        after(gym) { changeSet(today, benchPress.key, 1, set.copy(reps = 8)) }
        val sets = gym.state.value.selectedPlan!!.exercises[0].sets
        assertEquals(listOf(10, 8, 10), sets.map { it.reps })
        assertEquals(clock.millis(), sets[1].atMillis)
        after(gym) { changeSet(today, benchPress.key, 0, null) }
        assertFalse(gym.state.value.selectedPlan!!.exercises[0].isDone)
    }

    @Test
    fun `the workout time can be corrected and measured again`() = runTest {
        planMondays()
        val gym = gym()
        after(gym) { setAllDone(today) }
        val estimated = gym.state.value.selectedPlan!!.calories!!
        after(gym) { setMinutes(today, 60) }
        assertEquals(60, gym.state.value.selectedPlan!!.minutes)
        assertTrue(gym.state.value.selectedPlan!!.calories!! > estimated)
        after(gym) { setMinutes(today, null) }
        assertEquals(estimated, gym.state.value.selectedPlan!!.calories)
    }

    @Test
    fun `days ticked before calories existed still show them`() = runTest {
        repository.days.value = listOf(
            SavedDay(today, "w1", "Old", chestDay.exercises.map { DayExercise(it, isDone = true) }),
        )
        assertTrue(gym().state.value.selectedPlan!!.calories!! > 0)
    }

    @Test
    fun `history shows earlier sets of one exercise`() = runTest {
        val bench = DayExercise(benchPress.withUsualTarget(), sets = listOf(set))
        repository.days.value = listOf(
            SavedDay(today.minusDays(7), null, "", listOf(bench)),
            SavedDay(today, null, "", listOf(bench, DayExercise(plank.withUsualTarget(), isDone = true))),
        )
        fun history(key: String) =
            ExerciseHistoryViewModel(SavedStateHandle(mapOf(ARG_EXERCISE to key)), auth, repository, clock)
                .also { backgroundScope.launch { it.sessions.collect {} } }
        val benchHistory = history(benchPress.key)
        val plankHistory = history(plank.key)
        runCurrent()
        assertEquals(listOf(today, today.minusDays(7)), benchHistory.sessions.value!!.map { it.date })
        assertEquals(0, plankHistory.sessions.value!!.size)
    }

    @Test
    fun `typed sets are checked`() {
        val bench = DayExercise(benchPress.withUsualTarget())
        fun read(amount: String, weight: String, units: Units = Units.Metric) =
            bench.readSet(SetInput(amount, weight), set, units)
        assertEquals(LoggedSet(12, null, 42.5), read("12", "42,5"))
        assertEquals(LoggedSet(12, null, null), read("12", ""))
        assertEquals(LoggedSet(12, null, null), read("12", "0"))
        // Shown as 88.2 lb. Unchanged, it stays exactly 40 kg.
        assertEquals(40.0, read("12", "88.2", Units.Imperial)!!.weightKg!!, 0.0)
        assertEquals(45.36, read("12", "100", Units.Imperial)!!.weightKg!!, 0.01)
        listOf("" to "", "0" to "", "2.5" to "", "10" to "-1", "10" to "x", "10" to "1001").forEach { (reps, weight) ->
            assertNull("$reps $weight", read(reps, weight))
        }
        val run = DayExercise(running.withUsualTarget())
        val planned = LoggedSet(null, 600)
        assertEquals(SetInput("10", ""), run.toInput(planned, Units.Metric))
        assertEquals(1530, run.readSet(SetInput("25.5", ""), planned, Units.Metric)!!.seconds)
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
