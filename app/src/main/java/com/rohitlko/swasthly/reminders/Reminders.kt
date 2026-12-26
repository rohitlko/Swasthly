package com.rohitlko.swasthly.reminders

import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.domain.next
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/** Keeps the saved settings and Android's alarms in step. */
class Reminders @Inject constructor(
    private val authRepository: AuthRepository,
    private val store: ReminderStore,
    private val alarms: ReminderAlarms,
    private val clock: Clock,
) {
    fun load(): ReminderSettings = authRepository.user.value?.let { store.load(it.id) } ?: ReminderSettings()

    fun save(settings: ReminderSettings) {
        val userId = authRepository.user.value?.id ?: return
        store.save(userId, settings)
        schedule(settings)
    }

    /** Android forgets alarms when the phone restarts, and they need new times after a clock change. */
    fun scheduleAll() = schedule(load())

    fun scheduleNext(kind: ReminderKind) = alarms.set(kind, load().next(kind, LocalDateTime.now(clock)))

    /** Nobody should get another person's reminders. */
    fun turnOff() {
        store.clear()
        alarms.hideShown()
        schedule(ReminderSettings())
    }

    private fun schedule(settings: ReminderSettings) {
        val now = LocalDateTime.now(clock)
        ReminderKind.entries.forEach { alarms.set(it, settings.next(it, now)) }
    }
}
