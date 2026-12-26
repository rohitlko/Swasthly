package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.WORKOUT_MINUTES
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.food.NumberField

/** Corrects the workout time. */
@Composable
internal fun TimeDialog(minutes: Int, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(minutes.toString()) }
    var hasError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gym_time_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.gym_time_text))
                NumberField(text, { text = it }, R.string.gym_time_label, isError = hasError)
                if (hasError) FormError(R.string.gym_time_error)
                Text(stringResource(R.string.gym_calories_note), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton({
                val typed = text.trim().toIntOrNull()
                when {
                    text.isBlank() -> onSave(null)
                    typed == null || typed !in WORKOUT_MINUTES -> hasError = true
                    // Opening and closing the box shouldn't fix a time that is still being measured.
                    typed == minutes -> onDismiss()
                    else -> onSave(typed)
                }
            }) { Text(stringResource(R.string.gym_ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
