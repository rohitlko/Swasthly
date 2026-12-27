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

/** A few numbers about some weigh-ins, for example those of a month. */
data class WeightSummary(val count: Int, val average: Double, val lowest: Double, val highest: Double, val first: Double, val last: Double)

/** Null without any weigh-in. */
fun Map<LocalDate, Double>.weightSummary(): WeightSummary? {
    if (isEmpty()) return null
    return WeightSummary(size, values.average(), values.min(), values.max(), getValue(keys.min()), getValue(keys.max()))
}
