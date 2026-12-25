package com.rohitlko.swasthly.ui.profile

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

private const val CM_PER_INCH = 2.54
private const val KG_PER_POUND = 0.45359237

internal fun poundsToKg(pounds: Double) = pounds * KG_PER_POUND
internal fun kgToPounds(kg: Double) = kg / KG_PER_POUND
internal fun feetAndInchesToCm(feet: Double, inches: Double) = (feet * 12 + inches) * CM_PER_INCH

/** Rounded to the nearest inch, so 180 cm is 5 ft 11 in. */
internal fun cmToFeetAndInches(cm: Double): Pair<Int, Int> {
    val inches = (cm / CM_PER_INCH).roundToInt()
    return inches / 12 to inches % 12
}

/** Accepts both "70.5" and "70,5". "NaN" and "Infinity" count as numbers in Kotlin, but not here. */
internal fun parseNumber(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** At most one decimal, and none when it isn't needed: 70, 70.5. */
internal fun formatNumber(value: Double): String =
    BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

internal fun roundTo2Decimals(value: Double): Double =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
