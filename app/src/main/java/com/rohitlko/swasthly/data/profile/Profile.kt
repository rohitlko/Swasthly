package com.rohitlko.swasthly.data.profile

import java.time.LocalDate
import java.time.format.DateTimeParseException

// The "key" is what gets stored in Firestore. Never change one after launch.
enum class Sex(val key: String) { Female("female"), Male("male") }

enum class ActivityLevel(val key: String) {
    Sitting("sitting"),
    Light("light"),
    Active("active"),
    VeryActive("very_active"),
}

enum class Goal(val key: String) { Lose("lose"), Maintain("maintain"), Gain("gain") }

/** Only changes what the user sees. Everything is stored in cm and kg. */
enum class Units(val key: String) { Metric("metric"), Imperial("imperial") }

data class Profile(
    val firstName: String?,
    val birthDate: LocalDate,
    val sex: Sex,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: ActivityLevel,
    val goal: Goal,
    /** Null when the goal is to maintain weight. */
    val targetWeightKg: Double?,
    /** Null when the goal is to maintain weight. */
    val weeklyPaceKg: Double?,
    val units: Units,
)

internal fun Profile.toFields(): Map<String, Any> = buildMap {
    firstName?.let { put("firstName", it) }
    put("birthDate", birthDate.toString())
    put("sex", sex.key)
    put("heightCm", heightCm)
    put("weightKg", weightKg)
    put("activityLevel", activityLevel.key)
    put("goal", goal.key)
    targetWeightKg?.let { put("targetWeightKg", it) }
    weeklyPaceKg?.let { put("weeklyPaceKg", it) }
    put("units", units.key)
}

/** Returns null if something required is missing or unreadable. */
internal fun Map<String, Any?>.toProfile(): Profile? {
    return Profile(
        firstName = this["firstName"] as? String,
        birthDate = try {
            LocalDate.parse(this["birthDate"] as? String ?: return null)
        } catch (_: DateTimeParseException) {
            return null
        },
        sex = Sex.entries.find { it.key == this["sex"] } ?: return null,
        heightCm = number("heightCm") ?: return null,
        weightKg = number("weightKg") ?: return null,
        activityLevel = ActivityLevel.entries.find { it.key == this["activityLevel"] } ?: return null,
        goal = Goal.entries.find { it.key == this["goal"] } ?: return null,
        targetWeightKg = number("targetWeightKg"),
        weeklyPaceKg = number("weeklyPaceKg"),
        units = Units.entries.find { it.key == this["units"] } ?: return null,
    )
}

private fun Map<String, Any?>.number(key: String): Double? = (this[key] as? Number)?.toDouble()
