package com.rohitlko.swasthly.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class HabitStreaks(val current: Int, val best: Int)

/**
 * Counts the chosen days done in a row. Days that weren't chosen are skipped, and today only counts
 * once it's done: it can't break a streak before it's over.
 */
fun calculateStreaks(
    doneDates: Set<LocalDate>,
    weekdays: Set<DayOfWeek>,
    today: LocalDate,
): HabitStreaks {
    var day = doneDates.minOrNull() ?: return HabitStreaks(current = 0, best = 0)
    var current = 0
    var best = 0
    while (!day.isAfter(today)) {
        if (day.dayOfWeek in weekdays) {
            if (day in doneDates) current++ else if (day != today) current = 0
            best = maxOf(best, current)
        }
        day = day.plusDays(1)
    }
    return HabitStreaks(current, best)
}
