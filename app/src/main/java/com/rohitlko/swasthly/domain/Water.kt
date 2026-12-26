package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.profile.Units
import kotlin.math.roundToInt

private const val ML_PER_KG = 35
private const val ML_PER_US_FLUID_OUNCE = 29.5735

val DRINK_RANGE_ML = 1..2_000

/** The security rules use the same limits. */
val WATER_GOAL_RANGE_ML = 500..5_000

/** A common rule of thumb, rounded to 100 ml and kept within a sensible range. */
fun suggestedWaterGoalMl(weightKg: Double): Int =
    ((weightKg * ML_PER_KG / 100).roundToInt() * 100).coerceIn(1_500, 3_500)

/** Converts to what the user sees: ml, or US fluid ounces. */
fun mlToShown(ml: Int, units: Units): Int =
    if (units == Units.Metric) ml else (ml / ML_PER_US_FLUID_OUNCE).roundToInt()

fun shownToMl(amount: Double, units: Units): Int =
    (if (units == Units.Metric) amount else amount * ML_PER_US_FLUID_OUNCE).roundToInt()
