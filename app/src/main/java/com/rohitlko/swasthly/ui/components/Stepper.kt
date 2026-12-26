package com.rohitlko.swasthly.ui.components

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

/** A number with big buttons, for use in the middle of a workout. */
@Composable
internal fun Stepper(label: String, value: String, step: Double, lowest: Double, onChange: (String) -> Unit) {
    fun change(by: Double) {
        val next = ((parseNumber(value) ?: 0.0) + by).coerceIn(lowest, 9_999.0)
        onChange(if (next == 0.0) "" else formatNumber(next))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton({ change(-step) }, Modifier.size(56.dp)) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.gym_less, label))
        }
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.take(6)) },
            label = { Text(label) },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton({ change(step) }, Modifier.size(56.dp)) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.gym_more, label))
        }
    }
}
