package com.rohitlko.swasthly.ui.profile

import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.settings.Appearance
import com.rohitlko.swasthly.data.settings.AppearanceSettings
import com.rohitlko.swasthly.data.steps.FakeStepsSource
import com.rohitlko.swasthly.data.weight.FakeWeightRepository
import com.rohitlko.swasthly.domain.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val today = LocalDate.of(2026, 12, 27)
    private val weights = FakeWeightRepository()
    private val profiles = FakeProfileRepository()
    private val settings = object : AppearanceSettings {
        override val appearance = MutableStateFlow(Appearance.System)
        override fun set(appearance: Appearance) {
            this.appearance.value = appearance
        }
    }
    private val viewModel by lazy {
        ProfileViewModel(
            FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true)), weights, profiles, settings, FakeStepsSource(),
            Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC),
        )
    }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the first and newest weigh-in and the chosen appearance`() = runTest {
        weights.entries.value = listOf(3L, 0L, 9L).map { WeightEntry(today.minusDays(it), 70.0 + it) }
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        assertEquals(79.0, viewModel.state.value.weights!!.first.weightKg, 0.0)
        assertEquals(70.0, viewModel.state.value.weights!!.latest.weightKg, 0.0)
        viewModel.setAppearance(Appearance.Dark)
        runCurrent()
        assertEquals(Appearance.Dark, viewModel.state.value.appearance)
    }

    @Test
    fun `other units change nothing else, and a refused save says so`() = runTest {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.setUnits(testProfile, testProfile.units)
        runCurrent()
        assertEquals(0, profiles.saved.size)
        viewModel.setUnits(testProfile, Units.Imperial)
        runCurrent()
        assertEquals("me" to testProfile.copy(units = Units.Imperial), profiles.saved.single())
        profiles.acceptsSaves = false
        viewModel.setUnits(testProfile, Units.Imperial)
        runCurrent()
        assertEquals(R.string.profile_error_save, viewModel.state.value.error)
    }
}
