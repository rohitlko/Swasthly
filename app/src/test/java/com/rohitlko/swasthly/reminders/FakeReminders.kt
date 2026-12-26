package com.rohitlko.swasthly.reminders

import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import java.time.LocalDateTime

class FakeReminderStore : ReminderStore {
    private var saved: Pair<String, ReminderSettings>? = null
    override fun load(userId: String) = saved?.takeIf { it.first == userId }?.second ?: ReminderSettings()
    override fun save(userId: String, settings: ReminderSettings) {
        saved = userId to settings
    }
    override fun clear() {
        saved = null
    }
}

class FakeReminderAlarms : ReminderAlarms {
    val set = mutableMapOf<ReminderKind, LocalDateTime>()
    var hidden = 0
    override fun set(kind: ReminderKind, at: LocalDateTime?) {
        if (at == null) set.remove(kind) else set[kind] = at
    }
    override fun hideShown() {
        hidden++
    }
}
