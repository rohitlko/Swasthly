package com.rohitlko.swasthly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.reminders.EXTRA_KIND
import com.rohitlko.swasthly.ui.SwasthlyApp
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** The reminder that was tapped, until its screen is open. */
    private var tapped by mutableStateOf<ReminderKind?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Turning the phone, or coming back from the recent apps, isn't another tap.
        val isOld = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isOld) tapped = intent.reminder()
        enableEdgeToEdge()
        // Otherwise the launch picture would shine through when screens fade.
        window.setBackgroundDrawableResource(R.color.background)
        setContent {
            SwasthlyTheme {
                SwasthlyApp(tapped, onReminderOpened = { tapped = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.reminder()?.let { tapped = it }
    }

    private fun Intent.reminder(): ReminderKind? {
        val key = getStringExtra(EXTRA_KIND)
        return ReminderKind.entries.find { it.key == key }
    }
}
