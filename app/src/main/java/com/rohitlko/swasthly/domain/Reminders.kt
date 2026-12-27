package com.rohitlko.swasthly.domain

import com.rohitlko.swasthly.data.food.Meal
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

// The "key" is stored on the phone. Never change one after launch.
enum class ReminderKind(val key: String, val usualTime: LocalTime, val meal: Meal? = null) {
    Weight("weight", LocalTime.of(7, 0)),
    Breakfast("breakfast", LocalTime.of(9, 0), Meal.Breakfast),
    Lunch("lunch", LocalTime.of(13, 30), Meal.Lunch),
    Dinner("dinner", LocalTime.of(20, 30), Meal.Dinner),
    Snack("snack", LocalTime.of(17, 0), Meal.Snack),

    /** Repeats, starting at its time. */
    Water("water", LocalTime.of(10, 0)),
    Workout("workout", LocalTime.of(18, 0)),
    Habits("habits", LocalTime.of(21, 0)),
}

val WATER_HOURS = listOf(1, 2, 3)

data class ReminderSettings(
    val on: Set<ReminderKind> = emptySet(),
    /** Without a time here, the usual one counts. */
    val times: Map<ReminderKind, LocalTime> = emptyMap(),
    val waterUntil: LocalTime = LocalTime.of(20, 0),
    val waterEveryHours: Int = 2,
) {
    fun timeOf(kind: ReminderKind): LocalTime = times[kind] ?: kind.usualTime
}

/** When to remind next, strictly after [now]. Null if it's off. */
fun ReminderSettings.next(kind: ReminderKind, now: LocalDateTime): LocalDateTime? {
    if (kind !in on) return null
    val times = if (kind == ReminderKind.Water) waterTimes() else listOf(timeOf(kind))
    val today = now.toLocalDate()
    return times.map(today::atTime).firstOrNull { it > now } ?: today.plusDays(1).atTime(times.first())
}

/** At least the first one, even if the end is before the start. */
internal fun ReminderSettings.waterTimes(): List<LocalTime> {
    val from = timeOf(ReminderKind.Water)
    val step = waterEveryHours.coerceAtLeast(1)
    val count = Duration.between(from, waterUntil).toHours().coerceAtLeast(0) / step
    return (0..count).map { from.plusHours(it * step) }
}

data class PlannedReminder(val kind: ReminderKind, val time: LocalTime)

/** Everything that is on, in the order of the day. Each one may still stay quiet when it's already done. */
fun ReminderSettings.timeline(): List<PlannedReminder> = on.flatMap { kind ->
    (if (kind == ReminderKind.Water) waterTimes() else listOf(timeOf(kind))).map { PlannedReminder(kind, it) }
}.sortedWith(compareBy({ it.time }, { it.kind }))

/** The one that comes first after [now]. Null if everything is off. */
fun ReminderSettings.nextReminder(now: LocalDateTime): Pair<ReminderKind, LocalDateTime>? =
    on.sorted().mapNotNull { kind -> next(kind, now)?.let { kind to it } }.minByOrNull { it.second }

/** A phone that was off or asleep may deliver a reminder much later, when it no longer helps. */
fun isTooLate(planned: LocalDateTime, now: LocalDateTime): Boolean = Duration.between(planned, now).toMinutes() > 90
