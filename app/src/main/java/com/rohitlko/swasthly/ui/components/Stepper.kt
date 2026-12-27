package com.rohitlko.swasthly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.parseNumber
import kotlinx.coroutines.delay

/** A number with big buttons, for use in the middle of a workout. */
@Composable
internal fun Stepper(
    label: String,
    value: String,
    step: Double,
    lowest: Double,
    /** Where the first tap goes while nothing is entered, so nobody counts up from zero. */
    start: Double? = null,
    onChange: (String) -> Unit,
) {
    fun change(by: Double) {
        val next = if (start != null && value.isBlank()) start
        else ((parseNumber(value) ?: 0.0) + by).coerceIn(lowest, 9_999.0)
        onChange(if (next == 0.0) "" else formatNumber(next))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(R.drawable.ic_remove, stringResource(R.string.gym_less, label)) { change(-step) }
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.take(6)) },
            label = { Text(label) },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
        )
        StepButton(R.drawable.ic_add, stringResource(R.string.gym_more, label)) { change(step) }
    }
}

private const val HOLD_MILLIS = 450L
private const val SLOWEST_STEP_MILLIS = 160L
private const val FASTEST_STEP_MILLIS = 45L

/** Holding it down keeps counting, faster and faster. */
@Composable
internal fun StepButton(@DrawableRes icon: Int, description: String, onStep: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val isPressed by touches.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    var hasCounted by remember { mutableStateOf(false) }
    LaunchedEffect(isPressed) {
        if (!isPressed) return@LaunchedEffect
        hasCounted = false
        delay(HOLD_MILLIS)
        hasCounted = true
        var pause = SLOWEST_STEP_MILLIS
        while (true) {
            step()
            delay(pause)
            pause = (pause * 9 / 10).coerceAtLeast(FASTEST_STEP_MILLIS)
        }
    }
    FilledTonalIconButton(
        // Letting go after holding isn't one more step.
        onClick = { if (hasCounted) hasCounted = false else step() },
        modifier = Modifier
            .size(64.dp)
            .shrinkWhenPressed(touches),
        interactionSource = touches,
    ) { Icon(painterResource(icon), description) }
}
