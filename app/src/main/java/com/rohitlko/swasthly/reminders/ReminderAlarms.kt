package com.rohitlko.swasthly.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.rohitlko.swasthly.domain.ReminderKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

internal const val EXTRA_KIND = "kind"
internal const val EXTRA_PLANNED = "planned"

interface ReminderAlarms {
    /** Replaces the kind's earlier alarm. Null only cancels it. */
    fun set(kind: ReminderKind, at: LocalDateTime?)

    /** Removes notifications that are already showing. */
    fun hideShown()
}

/** Android may deliver these a few minutes late, which saves battery and needs no permission. */
class AndroidReminderAlarms @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notifier: Notifier,
) : ReminderAlarms {

    override fun hideShown() = notifier.hideAll()

    override fun set(kind: ReminderKind, at: LocalDateTime?) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java)
            // Only the action makes alarms of different kinds separate for Android.
            .setAction("com.rohitlko.swasthly.REMIND_${kind.key}")
            .putExtra(EXTRA_KIND, kind.key)
            .putExtra(EXTRA_PLANNED, at?.toString())
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) {
            manager.cancel(pending)
        } else {
            val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }
}
