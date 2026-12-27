package com.rohitlko.swasthly.ui.profile

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WEIGHT_RANGE_KG
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.domain.roundTo2Decimals
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

const val MAX_NAME_LENGTH = 50
private const val MINIMUM_AGE = 18L
private const val LOWEST_HEALTHY_BMI = 18.5
private val HEIGHT_RANGE_CM = 100.0..250.0

enum class ProfilePage { AboutYou, Body, Goal }

enum class ProfileField { BirthDate, Sex, Height, Weight, Activity, Goal, TargetWeight }

data class ProfileFormState(
    val page: ProfilePage = ProfilePage.AboutYou,
    /** When only this page is edited. Null goes through all of them. */
    val onlyPage: ProfilePage? = null,
    val firstName: String = "",
    val birthDate: LocalDate? = null,
    val sex: Sex? = null,
    val units: Units = Units.Metric,
    val heightCm: String = "",
    val heightFeet: String = "",
    val heightInches: String = "",
    /** In kg or pounds, depending on [units]. */
    val weight: String = "",
    val activityLevel: ActivityLevel? = null,
    val goal: Goal? = null,
    /** In kg or pounds, depending on [units]. */
    val targetWeight: String = "",
    val weeklyPaceKg: Double? = null,
    val errors: Map<ProfileField, Int> = emptyMap(),
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
) {
    val canGoBack: Boolean get() = page != (onlyPage ?: ProfilePage.AboutYou)

    /** Whether the button saves instead of going on. */
    val isLast: Boolean get() = onlyPage != null || page == ProfilePage.entries.last()

    val paceOptionsKg: List<Double>
        get() = when (goal) {
            Goal.Lose -> listOf(0.25, 0.5, 0.75)
            Goal.Gain -> listOf(0.25, 0.5)
            else -> emptyList()
        }
}

@HiltViewModel
class ProfileFormViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    var state by mutableStateOf(ProfileFormState(units = defaultUnits()))
        private set

    private var hasLoaded = false

    /** Fills the form with a saved profile. Only the first call counts, so typing is never lost. */
    fun load(profile: Profile, onlyPage: ProfilePage? = null) {
        if (hasLoaded) return
        hasLoaded = true
        state = ProfileFormState(
            page = onlyPage ?: ProfilePage.AboutYou,
            onlyPage = onlyPage,
            firstName = profile.firstName.orEmpty(),
            birthDate = profile.birthDate,
            sex = profile.sex,
            units = profile.units,
            weight = showWeight(profile.weightKg, profile.units),
            activityLevel = profile.activityLevel,
            goal = profile.goal,
            targetWeight = profile.targetWeightKg?.let { showWeight(it, profile.units) }.orEmpty(),
            weeklyPaceKg = profile.weeklyPaceKg,
        ).withHeight(profile.heightCm)
    }

    fun onFirstNameChange(value: String) {
        state = state.copy(firstName = value.take(MAX_NAME_LENGTH))
    }

    fun onBirthDateChange(value: LocalDate) {
        state = state.copy(birthDate = value).without(ProfileField.BirthDate)
    }

    fun onSexChange(value: Sex) {
        state = state.copy(sex = value).without(ProfileField.Sex)
    }

    fun onUnitsChange(value: Units) {
        val old = state
        if (value == old.units) return
        val heightCm = heightInCm(old)
        fun convert(weight: String) = weightInKg(weight, old.units)?.let { showWeight(it, value) }.orEmpty()
        state = old.copy(
            units = value,
            weight = convert(old.weight),
            targetWeight = convert(old.targetWeight),
            errors = emptyMap(),
        ).withHeight(heightCm)
    }

    fun onHeightCmChange(value: String) {
        state = state.copy(heightCm = value).without(ProfileField.Height)
    }

    fun onHeightFeetChange(value: String) {
        state = state.copy(heightFeet = value).without(ProfileField.Height)
    }

    fun onHeightInchesChange(value: String) {
        state = state.copy(heightInches = value).without(ProfileField.Height)
    }

    fun onWeightChange(value: String) {
        state = state.copy(weight = value).without(ProfileField.Weight)
    }

    fun onActivityLevelChange(value: ActivityLevel) {
        state = state.copy(activityLevel = value).without(ProfileField.Activity)
    }

    fun onGoalChange(value: Goal) {
        if (value == state.goal) return
        val defaultPace = when (value) {
            Goal.Lose -> 0.5
            Goal.Gain -> 0.25
            Goal.Maintain -> null
        }
        state = state.copy(goal = value, weeklyPaceKg = defaultPace)
            .without(ProfileField.Goal)
            .without(ProfileField.TargetWeight)
    }

    fun onTargetWeightChange(value: String) {
        state = state.copy(targetWeight = value).without(ProfileField.TargetWeight)
    }

    fun onWeeklyPaceChange(kg: Double) {
        state = state.copy(weeklyPaceKg = kg)
    }

    /** Returns false on the first page, where there is nothing to go back to. */
    fun back(): Boolean {
        if (state.isSaving) return true
        if (!state.canGoBack) return false
        val previous = state.onlyPage ?: ProfilePage.entries[state.page.ordinal - 1]
        state = state.copy(page = previous, errors = emptyMap(), saveError = null)
        return true
    }

    /** Checks this page, then moves on, or saves if it was the last one. */
    fun next(userId: String) {
        if (state.isSaving) return
        val errors = errorsOn(state.page)
        state = state.copy(errors = errors, saveError = null)
        if (errors.isNotEmpty()) return

        if (state.onlyPage != null) {
            // A new weight can make the target impossible, for example. Then that page is next.
            val wrong = ProfilePage.entries.find { errorsOn(it).isNotEmpty() }
            if (wrong == null) save(userId) else state = state.copy(page = wrong, errors = errorsOn(wrong))
            return
        }
        val nextPage = ProfilePage.entries.getOrNull(state.page.ordinal + 1)
        if (nextPage != null) state = state.copy(page = nextPage) else save(userId)
    }

    private fun errorsOn(page: ProfilePage) = when (page) {
        ProfilePage.AboutYou -> aboutYouErrors(state)
        ProfilePage.Body -> bodyErrors(state)
        ProfilePage.Goal -> goalErrors(state)
    }

    /** The calorie target for what is chosen so far. Null while something it needs is missing. */
    fun calorieTarget(): Int? {
        if (aboutYouErrors(state).isNotEmpty() || bodyErrors(state).isNotEmpty()) return null
        // The target weight itself makes no difference, so it may still be missing.
        val profile = state.copy(targetWeight = state.weight).toProfile() ?: return null
        return calculateCaloriePlan(profile, LocalDate.now(clock)).target
    }

    private fun save(userId: String) {
        val profile = state.toProfile() ?: return
        state = state.copy(isSaving = true)
        viewModelScope.launch {
            val saved = profileRepository.save(userId, profile)
            state = state.copy(
                isSaving = false,
                isSaved = saved,
                saveError = R.string.profile_error_save.takeUnless { saved },
            )
        }
    }

    private fun aboutYouErrors(form: ProfileFormState) = buildMap {
        val today = LocalDate.now(clock)
        when {
            form.birthDate == null -> put(ProfileField.BirthDate, R.string.profile_error_birth_date)
            form.birthDate.isAfter(today.minusYears(MINIMUM_AGE)) ->
                put(ProfileField.BirthDate, R.string.profile_error_under_18)
        }
        if (form.sex == null) put(ProfileField.Sex, R.string.profile_error_choose)
    }

    private fun bodyErrors(form: ProfileFormState) = buildMap {
        val isMetric = form.units == Units.Metric
        if (heightInCm(form)?.let { it in HEIGHT_RANGE_CM } != true) {
            put(
                ProfileField.Height,
                if (isMetric) R.string.profile_error_height_cm else R.string.profile_error_height_ft,
            )
        }
        if (weightInKg(form.weight, form.units)?.let { it in WEIGHT_RANGE_KG } != true) {
            put(ProfileField.Weight, weightRangeError(form.units))
        }
    }

    private fun goalErrors(form: ProfileFormState) = buildMap {
        if (form.activityLevel == null) put(ProfileField.Activity, R.string.profile_error_choose)
        if (form.goal == null) put(ProfileField.Goal, R.string.profile_error_choose)
        if (form.goal == null || form.goal == Goal.Maintain) return@buildMap

        val target = weightInKg(form.targetWeight, form.units)
        val current = weightInKg(form.weight, form.units) ?: return@buildMap
        val heightMetres = (heightInCm(form) ?: return@buildMap) / 100
        val error = when {
            target == null || target !in WEIGHT_RANGE_KG -> weightRangeError(form.units)
            form.goal == Goal.Lose && target >= current -> R.string.profile_error_target_not_lower
            form.goal == Goal.Gain && target <= current -> R.string.profile_error_target_not_higher
            form.goal == Goal.Lose && target / (heightMetres * heightMetres) < LOWEST_HEALTHY_BMI ->
                R.string.profile_error_target_too_low
            else -> null
        }
        if (error != null) put(ProfileField.TargetWeight, error)
    }

    private fun ProfileFormState.toProfile(): Profile? {
        val hasTarget = goal != Goal.Maintain
        return Profile(
            firstName = firstName.trim().ifEmpty { null },
            birthDate = birthDate ?: return null,
            sex = sex ?: return null,
            heightCm = heightInCm(this) ?: return null,
            weightKg = weightInKg(weight, units) ?: return null,
            activityLevel = activityLevel ?: return null,
            goal = goal ?: return null,
            targetWeightKg = if (hasTarget) weightInKg(targetWeight, units) ?: return null else null,
            weeklyPaceKg = if (hasTarget) weeklyPaceKg ?: return null else null,
            units = units,
        )
    }
}

private fun defaultUnits(): Units =
    if (Locale.getDefault().country in setOf("US", "LR", "MM")) Units.Imperial else Units.Metric

@StringRes
internal fun weightRangeError(units: Units): Int =
    if (units == Units.Metric) R.string.profile_error_weight_kg else R.string.profile_error_weight_lb

private fun ProfileFormState.without(field: ProfileField) = copy(errors = errors - field)

private fun ProfileFormState.withHeight(cm: Double?): ProfileFormState {
    val (feet, inches) = cm?.let(::cmToFeetAndInches) ?: (null to null)
    return copy(
        heightCm = cm?.let(::formatNumber).orEmpty(),
        heightFeet = feet?.toString().orEmpty(),
        heightInches = inches?.toString().orEmpty(),
    )
}

private fun heightInCm(form: ProfileFormState): Double? {
    if (form.units == Units.Metric) return parseNumber(form.heightCm)?.let(::roundTo2Decimals)
    val feet = parseNumber(form.heightFeet) ?: return null
    val inches = if (form.heightInches.isBlank()) 0.0 else parseNumber(form.heightInches) ?: return null
    if (feet < 0 || inches !in 0.0..<12.0) return null
    return roundTo2Decimals(feetAndInchesToCm(feet, inches))
}

internal fun weightInKg(text: String, units: Units): Double? {
    val number = parseNumber(text) ?: return null
    return roundTo2Decimals(if (units == Units.Metric) number else poundsToKg(number))
}

internal fun showWeight(kg: Double, units: Units): String =
    formatNumber(if (units == Units.Metric) kg else kgToPounds(kg))
