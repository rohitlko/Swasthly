package com.rohitlko.swasthly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.data.settings.Appearance
import com.rohitlko.swasthly.data.settings.AppearanceSettings
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.reminders.EXTRA_KIND
import com.rohitlko.swasthly.ui.SwasthlyApp
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appearanceSettings: AppearanceSettings

    /** The reminder that was tapped, until its screen is open. */
    private var tapped by mutableStateOf<ReminderKind?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Turning the phone, or coming back from the recent apps, isn't another tap.
        val isOld = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isOld) tapped = intent.reminder()
        enableEdgeToEdge()
        setContent {
            val appearance by appearanceSettings.appearance.collectAsStateWithLifecycle()
            val isDark = when (appearance) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            SwasthlyTheme(isDark) {
                val background = MaterialTheme.colorScheme.background.toArgb()
                LaunchedEffect(isDark) {
                    // The clock and the phone's own buttons have to stay readable.
                    val clear = Color.Transparent.toArgb()
                    val style = SystemBarStyle.auto(clear, clear) { isDark }
                    enableEdgeToEdge(style, style)
                    // Otherwise the launch picture would shine through when screens fade.
                    window.setBackgroundDrawable(background.toDrawable())
                }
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
