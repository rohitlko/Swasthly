package com.rohitlko.swasthly.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.isTooLate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import javax.inject.Inject

/** Android gives a receiver about ten seconds. */
private const val CHECK_MILLIS = 7_000L

/** A reminder is due. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var reminders: Reminders
    @Inject lateinit var checker: ReminderChecker
    @Inject lateinit var notifier: Notifier

    override fun onReceive(context: Context, intent: Intent) {
        val kind = ReminderKind.entries.find { it.key == intent.getStringExtra(EXTRA_KIND) } ?: return
        val userId = authRepository.user.value?.id ?: return
        val isOn = kind in reminders.load().on
        reminders.scheduleNext(kind)
        val planned = intent.getStringExtra(EXTRA_PLANNED)?.let(LocalDateTime::parse)
        if (!isOn || planned != null && isTooLate(planned, LocalDateTime.now())) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Without an answer in time, a daily reminder is better shown than lost.
                val isNeeded = withTimeoutOrNull(CHECK_MILLIS) { checker.isNeeded(kind, userId) }
                if (isNeeded ?: (kind != ReminderKind.Workout)) notifier.show(kind)
            } finally {
                pending.finish()
            }
        }
    }
}

/** The phone restarted, the app was updated, or the clock or time zone changed. */
@AndroidEntryPoint
class RescheduleReceiver : BroadcastReceiver() {

    @Inject lateinit var reminders: Reminders

    override fun onReceive(context: Context, intent: Intent) = reminders.scheduleAll()
}
