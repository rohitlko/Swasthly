package com.rohitlko.swasthly.domain

import java.math.BigDecimal
import java.math.RoundingMode

internal fun roundTo2Decimals(value: Double): Double =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
