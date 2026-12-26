package com.rohitlko.swasthly.reminders

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.time.format.DateTimeParseException
import javax.inject.Inject

/** Kept on this phone only, for one account. */
interface ReminderStore {
    /** Everything is off if another account, or nobody, set reminders here. */
    fun load(userId: String): ReminderSettings
    fun save(userId: String, settings: ReminderSettings)
    fun clear()
}

private const val USER = "userId"
private const val ON = "on"
private const val WATER_UNTIL = "waterUntil"
private const val WATER_HOURS = "waterEveryHours"

class PhoneReminderStore @Inject constructor(@ApplicationContext context: Context) : ReminderStore {

    private val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    override fun load(userId: String): ReminderSettings {
        if (preferences.getString(USER, null) != userId) return ReminderSettings()
        val usual = ReminderSettings()
        val on = preferences.getStringSet(ON, null).orEmpty()
        return ReminderSettings(
            on = ReminderKind.entries.filter { it.key in on }.toSet(),
            times = ReminderKind.entries.mapNotNull { kind -> preferences.time(kind.key)?.let { kind to it } }.toMap(),
            waterUntil = preferences.time(WATER_UNTIL) ?: usual.waterUntil,
            waterEveryHours = preferences.getInt(WATER_HOURS, usual.waterEveryHours),
        )
    }

    override fun save(userId: String, settings: ReminderSettings) = preferences.edit {
        clear()
        putString(USER, userId)
        putStringSet(ON, settings.on.map { it.key }.toSet())
        settings.times.forEach { (kind, time) -> putString(kind.key, time.toString()) }
        putString(WATER_UNTIL, settings.waterUntil.toString())
        putInt(WATER_HOURS, settings.waterEveryHours)
    }

    override fun clear() = preferences.edit { clear() }

    private fun SharedPreferences.time(key: String): LocalTime? =
        try {
            getString(key, null)?.let(LocalTime::parse)
        } catch (_: DateTimeParseException) {
            null
        }
}
