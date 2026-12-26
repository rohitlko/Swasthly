package com.rohitlko.swasthly.domain

import java.time.LocalDate
import java.time.YearMonth

private val FIRST_DAY: LocalDate = LocalDate.of(2000, 1, 1)

/** The day and month a page shows. Without a choice it follows today, also after midnight. */
data class ShownDay(
    val today: LocalDate,
    private val chosen: LocalDate? = null,
    private val chosenMonth: YearMonth? = null,
) {
    val day: LocalDate get() = chosen ?: today
    val month: YearMonth get() = chosenMonth ?: YearMonth.from(day)
    val isToday: Boolean get() = day == today
    val isThisMonth: Boolean get() = month == YearMonth.from(today)

    /** Days in the future can't be chosen. */
    fun choose(day: LocalDate): ShownDay =
        if (day !in FIRST_DAY..today) this else ShownDay(today, day.takeIf { it != today })

    fun moveMonth(by: Long): ShownDay =
        copy(chosenMonth = month.plusMonths(by).coerceIn(YearMonth.from(FIRST_DAY), YearMonth.from(today)))
}
