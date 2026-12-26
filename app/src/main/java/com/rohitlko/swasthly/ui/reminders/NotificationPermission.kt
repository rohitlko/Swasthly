package com.rohitlko.swasthly.ui.reminders

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit

internal fun Context.canNotify(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()

internal fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

/** Returns a function that asks for permission if it's missing. Older phones don't need to ask. */
@Composable
internal fun rememberNotificationRequest(onAnswer: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswer() }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !context.canNotify()) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private const val ASKED_FOR_REST = "askedForRest"

/** The first rest timer asks once, so it can also signal with the phone locked. Later ones never do. */
@Composable
internal fun AskOnceForRestAlert() {
    val context = LocalContext.current
    val ask = rememberNotificationRequest()
    LaunchedEffect(Unit) {
        val preferences = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
        if (!preferences.getBoolean(ASKED_FOR_REST, false)) {
            preferences.edit { putBoolean(ASKED_FOR_REST, true) }
            ask()
        }
    }
}
