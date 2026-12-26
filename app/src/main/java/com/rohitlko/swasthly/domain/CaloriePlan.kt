package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val CALORIES_PER_KG = 7_700
private const val DAYS_PER_WEEK = 7

/** All values are calories per day. */
data class CaloriePlan(
    /** What the body uses at complete rest. */
    val resting: Int,
    /** What keeps the weight steady, including activity. */
    val maintenance: Int,
    /** Added for the goal: negative to lose weight, positive to gain, zero to maintain. */
    val goalAdjustment: Int,
    val target: Int,
    /** The lowest target we ever suggest for this person. */
    val minimum: Int,
    /** True when the goal asked for less than [minimum]. */
    val isLimited: Boolean,
) {
    /** The weight loss to expect at [target], which is slower than chosen when [isLimited]. */
    val expectedWeeklyLossKg: Double
        get() = ((maintenance - target) * DAYS_PER_WEEK / CALORIES_PER_KG.toDouble()).coerceAtLeast(0.0)
}

/** Uses the Mifflin-St Jeor formula, then adjusts for activity and the goal. */
fun calculateCaloriePlan(profile: Profile, today: LocalDate): CaloriePlan {
    val age = ChronoUnit.YEARS.between(profile.birthDate, today)
    val sexConstant = if (profile.sex == Sex.Female) -161 else 5
    val resting = 10 * profile.weightKg + 6.25 * profile.heightCm - 5 * age + sexConstant
    val maintenance = roundToTen(resting * profile.activityLevel.multiplier)

    val dailyChange = (profile.weeklyPaceKg ?: 0.0) * CALORIES_PER_KG / DAYS_PER_WEEK
    val goalAdjustment = when (profile.goal) {
        Goal.Lose -> -dailyChange
        Goal.Maintain -> 0.0
        Goal.Gain -> dailyChange
    }.roundToInt()

    val wanted = roundToTen((maintenance + goalAdjustment).toDouble())
    val minimum = if (profile.sex == Sex.Female) 1_200 else 1_500
    return CaloriePlan(
        resting = roundToTen(resting),
        maintenance = maintenance,
        goalAdjustment = goalAdjustment,
        target = maxOf(wanted, minimum),
        minimum = minimum,
        isLimited = wanted < minimum,
    )
}

private val ActivityLevel.multiplier: Double
    get() = when (this) {
        ActivityLevel.Sitting -> 1.2
        ActivityLevel.Light -> 1.375
        ActivityLevel.Active -> 1.55
        ActivityLevel.VeryActive -> 1.725
    }

private fun roundToTen(value: Double): Int = (value / 10).roundToInt() * 10
