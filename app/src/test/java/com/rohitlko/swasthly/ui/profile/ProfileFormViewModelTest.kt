package com.rohitlko.swasthly.ui.profile

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.profile.testProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileFormViewModelTest {

    private val repository = FakeProfileRepository()
    private val clock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var viewModel: ProfileFormViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = ProfileFormViewModel(repository, clock)
        viewModel.onUnitsChange(Units.Metric)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun fillAboutYou() {
        viewModel.onFirstNameChange(" Asha ")
        viewModel.onBirthDateChange(testProfile.birthDate)
        viewModel.onSexChange(Sex.Female)
        viewModel.next("1")
    }

    private fun fillBody() {
        viewModel.onHeightCmChange("165")
        viewModel.onWeightChange("70")
        viewModel.next("1")
    }

    private fun fillGoal(goal: Goal, target: String) {
        viewModel.onActivityLevelChange(ActivityLevel.Light)
        viewModel.onGoalChange(goal)
        viewModel.onTargetWeightChange(target)
        viewModel.next("1")
    }

    @Test
    fun `filling every page saves the profile once`() = runTest {
        fillAboutYou()
        fillBody()
        fillGoal(Goal.Lose, "62")
        viewModel.next("1")
        advanceUntilIdle()

        assertEquals(listOf("1" to testProfile), repository.saved)
        assertTrue(viewModel.state.isSaved)
    }

    @Test
    fun `maintaining weight saves no target or pace`() = runTest {
        fillAboutYou()
        fillBody()
        fillGoal(Goal.Lose, "bad")
        fillGoal(Goal.Maintain, "bad")
        advanceUntilIdle()

        val profile = repository.saved.single().second
        assertNull(profile.targetWeightKg)
        assertNull(profile.weeklyPaceKg)
    }

    @Test
    fun `empty pages can't be skipped`() {
        viewModel.next("1")
        assertEquals(ProfilePage.AboutYou, viewModel.state.page)
        assertEquals(setOf(ProfileField.BirthDate, ProfileField.Sex), viewModel.state.errors.keys)
        fillAboutYou()

        viewModel.next("1")
        assertEquals(setOf(ProfileField.Height, ProfileField.Weight), viewModel.state.errors.keys)
        fillBody()

        viewModel.next("1")
        assertEquals(setOf(ProfileField.Activity, ProfileField.Goal), viewModel.state.errors.keys)
    }

    @Test
    fun `you can join on your 18th birthday but not the day before`() {
        viewModel.onSexChange(Sex.Male)
        viewModel.onBirthDateChange(LocalDate.of(2008, 12, 26))
        viewModel.next("1")
        assertEquals(R.string.profile_error_under_18, viewModel.state.errors[ProfileField.BirthDate])

        viewModel.onBirthDateChange(LocalDate.of(2008, 12, 25))
        viewModel.next("1")
        assertEquals(ProfilePage.Body, viewModel.state.page)
    }

    @Test
    fun `impossible height and weight are refused`() {
        fillAboutYou()
        listOf("17" to "700", "abc" to "", "-170" to "-70", "NaN" to "Infinity").forEach { (height, weight) ->
            viewModel.onHeightCmChange(height)
            viewModel.onWeightChange(weight)
            viewModel.next("1")
            assertEquals(
                "$height / $weight",
                setOf(ProfileField.Height, ProfileField.Weight),
                viewModel.state.errors.keys,
            )
        }
    }

    @Test
    fun `the target has to match the goal and stay healthy`() {
        fillAboutYou()
        fillBody()
        fun errorFor(goal: Goal, target: String): Int? {
            fillGoal(goal, target)
            return viewModel.state.errors[ProfileField.TargetWeight]
        }
        assertEquals(R.string.profile_error_target_not_lower, errorFor(Goal.Lose, "70"))
        assertEquals(R.string.profile_error_target_not_higher, errorFor(Goal.Gain, "70"))
        assertEquals(R.string.profile_error_target_too_low, errorFor(Goal.Lose, "50")) // BMI 18.4
        assertNull(errorFor(Goal.Lose, "50.5")) // BMI 18.5
    }

    @Test
    fun `switching units converts what was typed`() {
        viewModel.onHeightCmChange("180")
        viewModel.onWeightChange("70,5")
        viewModel.onUnitsChange(Units.Imperial)
        with(viewModel.state) {
            assertEquals("5" to "11", heightFeet to heightInches)
            assertEquals("155.4", weight)
        }
    }

    @Test
    fun `pounds and feet are stored as kg and cm`() = runTest {
        fillAboutYou()
        viewModel.onUnitsChange(Units.Imperial)
        viewModel.onHeightFeetChange("5")
        viewModel.onHeightInchesChange("11")
        viewModel.onWeightChange("200")
        viewModel.next("1")
        fillGoal(Goal.Lose, "180")
        advanceUntilIdle()

        with(repository.saved.single().second) {
            assertEquals(180.34, heightCm, 0.0)
            assertEquals(90.72, weightKg, 0.0)
            assertEquals(81.65, targetWeightKg!!, 0.0)
        }
    }

    @Test
    fun `editing and saving without changes keeps the profile the same`() = runTest {
        viewModel.load(testProfile)
        repeat(3) { viewModel.next("1") }
        advanceUntilIdle()

        assertEquals(testProfile, repository.saved.single().second)
    }

    @Test
    fun `loading again does not overwrite typing`() {
        viewModel.load(testProfile)
        viewModel.onFirstNameChange("Ash")
        viewModel.load(testProfile)

        assertEquals("Ash", viewModel.state.firstName)
    }

    @Test
    fun `a refused save shows an error and keeps the form`() = runTest {
        repository.acceptsSaves = false
        viewModel.load(testProfile)
        repeat(3) { viewModel.next("1") }
        advanceUntilIdle()

        assertEquals(R.string.profile_error_save, viewModel.state.saveError)
        assertFalse(viewModel.state.isSaved)
        assertFalse(viewModel.state.isSaving)
        assertEquals("70", viewModel.state.weight)
    }

    @Test
    fun `only one page can be edited`() = runTest {
        viewModel.load(testProfile, ProfilePage.AboutYou)
        viewModel.onFirstNameChange("Ash")
        viewModel.next("1")
        advanceUntilIdle()
        assertEquals(testProfile.copy(firstName = "Ash"), repository.saved.single().second)
        assertFalse(viewModel.back())
    }

    @Test
    fun `a weight that makes the target impossible leads to the goal`() = runTest {
        viewModel.load(testProfile, ProfilePage.Body)
        viewModel.onWeightChange("60")
        viewModel.next("1")
        advanceUntilIdle()
        assertTrue(repository.saved.isEmpty())
        assertEquals(ProfilePage.Goal, viewModel.state.page)
        assertEquals(R.string.profile_error_target_not_lower, viewModel.state.errors[ProfileField.TargetWeight])
        // Back goes to the page that was opened, and only then leaves.
        assertTrue(viewModel.back())
        assertEquals(ProfilePage.Body, viewModel.state.page)
        assertFalse(viewModel.back())
        viewModel.next("1")
        viewModel.onTargetWeightChange("55")
        viewModel.next("1")
        advanceUntilIdle()
        assertEquals(55.0, repository.saved.single().second.targetWeightKg!!, 0.0)
    }

    @Test
    fun `the calorie target follows the choices`() {
        assertNull(viewModel.calorieTarget())
        fillAboutYou()
        fillBody()
        assertNull(viewModel.calorieTarget())
        viewModel.onActivityLevelChange(ActivityLevel.Light)
        viewModel.onGoalChange(Goal.Maintain)
        val steady = viewModel.calorieTarget()!!
        // Known before a target weight is entered.
        viewModel.onGoalChange(Goal.Lose)
        assertTrue(viewModel.calorieTarget()!! < steady)
        viewModel.onHeightCmChange("17")
        assertNull(viewModel.calorieTarget())
    }

    @Test
    fun `back goes one page back, and leaves on the first page`() {
        fillAboutYou()
        assertTrue(viewModel.back())
        assertEquals(ProfilePage.AboutYou, viewModel.state.page)
        assertFalse(viewModel.back())
    }
}
