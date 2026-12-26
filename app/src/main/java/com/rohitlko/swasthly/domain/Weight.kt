package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import java.time.LocalDate

/** The profile and the security rules use the same limits. */
val WEIGHT_RANGE_KG = 30.0..300.0

data class WeightEntry(val day: LocalDate, val weightKg: Double)

/** True once [weightKg] is at or past the target. */
fun Profile.hasReachedTarget(weightKg: Double): Boolean {
    val target = targetWeightKg ?: return false
    return when (goal) {
        Goal.Lose -> weightKg <= target
        Goal.Gain -> weightKg >= target
        Goal.Maintain -> false
    }
}

/**
 * Whether the profile should follow this weigh-in, so the calorie target stays right. An older
 * date doesn't count. Past the target, the profile first needs a new goal.
 */
fun Profile.follows(entry: WeightEntry, others: List<WeightEntry>): Boolean =
    others.none { it.day > entry.day } && !hasReachedTarget(entry.weightKg)
