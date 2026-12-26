package com.rohitlko.swasthly.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rohitlko.swasthly.MainActivity
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.ReminderKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val REMINDERS = "reminders"
private const val REST = "rest"
private const val REST_ID = 100
private const val REST_SHOWN_MILLIS = 2 * 60_000L
private val REST_VIBRATION = longArrayOf(0, 400, 200, 400)

/** Shows the app's notifications. Without permission, nothing happens. */
class Notifier @Inject constructor(@ApplicationContext private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun show(kind: ReminderKind) {
        channel(REMINDERS, R.string.reminders_title, NotificationManagerCompat.IMPORTANCE_DEFAULT)
        val (title, text) = kind.notificationTexts()
        notify(kind.ordinal, builder(REMINDERS, title, text, kind).build())
    }

    fun showRestOver() {
        channel(REST, R.string.rest_over_channel, NotificationManagerCompat.IMPORTANCE_HIGH, REST_VIBRATION)
        val notification = builder(REST, R.string.rest_over_title, R.string.rest_over_text, ReminderKind.Workout)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(REST_VIBRATION)
            .setTimeoutAfter(REST_SHOWN_MILLIS)
            .build()
        notify(REST_ID, notification)
    }

    fun hideRestOver() = manager.cancel(REST_ID)

    fun hideAll() = manager.cancelAll()

    private fun builder(channel: String, @StringRes title: Int, @StringRes text: Int, opens: ReminderKind) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(text))
            .setContentIntent(open(opens))
            .setAutoCancel(true)
            // What it's about stays hidden on a locked phone that hides private notifications.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)

    private fun open(kind: ReminderKind): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction("com.rohitlko.swasthly.OPEN_${kind.key}")
            .putExtra(EXTRA_KIND, kind.key)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun channel(id: String, @StringRes name: Int, importance: Int, vibration: LongArray? = null) {
        val channel = NotificationChannelCompat.Builder(id, importance).setName(context.getString(name))
        if (vibration != null) channel.setVibrationEnabled(true).setVibrationPattern(vibration)
        manager.createNotificationChannel(channel.build())
    }

    private fun notify(id: Int, notification: android.app.Notification) {
        val isAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (isAllowed) manager.notify(id, notification)
    }
}

private fun ReminderKind.notificationTexts(): Pair<Int, Int> = when (this) {
    ReminderKind.Weight -> R.string.remind_weight_title to R.string.remind_weight_text
    ReminderKind.Breakfast -> R.string.remind_breakfast_title to R.string.remind_meal_text
    ReminderKind.Lunch -> R.string.remind_lunch_title to R.string.remind_meal_text
    ReminderKind.Dinner -> R.string.remind_dinner_title to R.string.remind_meal_text
    ReminderKind.Snack -> R.string.remind_snack_title to R.string.remind_meal_text
    ReminderKind.Water -> R.string.remind_water_title to R.string.remind_water_text
    ReminderKind.Workout -> R.string.remind_workout_title to R.string.remind_workout_text
    ReminderKind.Habits -> R.string.remind_habits_title to R.string.remind_habits_text
}
