package com.rohitlko.swasthly.reminders

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.AlarmManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val VIBRATE_MILLIS = 600L

interface RestAlert {
    /** Signals when the rest is over, instead of any earlier one. Null cancels it. */
    fun set(endsAtMillis: Long?)
}

/** Vibrates while the app is on screen. Otherwise, or with the phone locked, shows a notification. */
@Singleton
class AndroidRestAlert @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notifier: Notifier,
) : RestAlert {

    private val manager = context.getSystemService(AlarmManager::class.java)
    private val listener = AlarmManager.OnAlarmListener {
        if (isOnScreen()) vibrate() else notifier.showRestOver()
    }

    override fun set(endsAtMillis: Long?) {
        manager.cancel(listener)
        notifier.hideRestOver()
        if (endsAtMillis == null) return
        val handler = Handler(Looper.getMainLooper())
        if (canBeExact()) {
            manager.setExact(AlarmManager.RTC_WAKEUP, endsAtMillis, "rest", listener, handler)
        } else {
            manager.set(AlarmManager.RTC_WAKEUP, endsAtMillis, "rest", listener, handler)
        }
    }

    /**
     * An alarm that only works while the app is running needs no permission, except on Android 12.
     * There it's granted from the start, but the user can take it away.
     */
    private fun canBeExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2 ||
            manager.canScheduleExactAlarms()

    /** A locked phone counts as not on screen. */
    private fun isOnScreen(): Boolean {
        val info = RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun vibrate() {
        context.getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createOneShot(VIBRATE_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
