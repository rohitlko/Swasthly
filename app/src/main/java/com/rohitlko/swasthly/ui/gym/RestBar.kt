package com.rohitlko.swasthly.ui.gym

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 200L
private const val LATE_MILLIS = 3_000L
private const val VIBRATE_MILLIS = 600L

/** Counts down the rest, then vibrates. The screen stays on meanwhile. */
@Composable
internal fun RestBar(rest: Rest?, onAdd: (seconds: Int) -> Unit, onEnd: () -> Unit) {
    if (rest == null) return
    val context = LocalContext.current
    var left by remember(rest) { mutableLongStateOf(rest.endsAtMillis - System.currentTimeMillis()) }
    LaunchedEffect(rest) {
        while (left > 0) {
            delay(TICK_MILLIS)
            left = rest.endsAtMillis - System.currentTimeMillis()
        }
        // Nobody needs a signal for a rest that ended while the app was closed.
        if (left > -LATE_MILLIS) context.vibrate()
        onEnd()
    }
    val seconds = ((left + 999) / 1000).coerceAtLeast(0).toInt()
    Surface(Modifier.keepScreenOn(), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = { (left / (rest.seconds * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surface,
                drawStopIndicator = {},
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.gym_rest_left, "%d:%02d".format(locale(), seconds / 60, seconds % 60)),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton({ onAdd(15) }) { Text(stringResource(R.string.gym_rest_more)) }
                Button(onEnd) { Text(stringResource(R.string.gym_rest_skip)) }
            }
        }
    }
}

private fun Context.vibrate() {
    getSystemService(Vibrator::class.java)
        ?.vibrate(VibrationEffect.createOneShot(VIBRATE_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE))
}
