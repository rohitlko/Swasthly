package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlin.math.ceil

/** The first and the newest weigh-in. */
data class WeightEnds(val first: WeightEntry, val latest: WeightEntry)

data class WayToGoal(
    val startKg: Double,
    val nowKg: Double,
    val targetKg: Double,
    /** From 0 to 1. */
    val progress: Float,
    val leftKg: Double,
    /** Roughly, at the chosen pace. Null once it's reached, or if it would take very long. */
    val reachedOn: LocalDate?,
)

/** Further away than this, a date would only be a guess. */
private const val LONGEST_WEEKS = 260

/** Null without a target weight. */
fun wayToGoal(profile: Profile, ends: WeightEnds, today: LocalDate): WayToGoal? {
    val target = profile.targetWeightKg ?: return null
    // Reaching the target doesn't change the weight in the profile, see hasReachedTarget.
    val isReached = profile.hasReachedTarget(ends.latest.weightKg)
    val now = if (isReached) ends.latest.weightKg else profile.weightKg
    val left = if (isReached) 0.0 else (now - target).absoluteValue
    // Someone who moved away from the target first starts at zero, never below.
    val start = if (profile.goal == Goal.Lose) maxOf(ends.first.weightKg, now) else minOf(ends.first.weightKg, now)
    val whole = (start - target).absoluteValue
    val plan = calculateCaloriePlan(profile, today)
    // Never eating too little can make it slower than what was chosen.
    val pace = if (profile.goal == Goal.Lose && plan.isLimited) plan.expectedWeeklyLossKg else profile.weeklyPaceKg ?: 0.0
    val weeks = if (pace > 0) ceil(left / pace) else Double.MAX_VALUE
    return WayToGoal(
        startKg = start,
        nowKg = now,
        targetKg = target,
        progress = if (isReached || whole == 0.0) 1f else (1 - left / whole).coerceIn(0.0, 1.0).toFloat(),
        leftKg = left,
        reachedOn = if (isReached || weeks > LONGEST_WEEKS) null else today.plusWeeks(weeks.toLong()),
    )
}
