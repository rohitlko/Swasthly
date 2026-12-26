package com.rohitlko.swasthly.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rohitlko.swasthly.R

/** The period on screen, with arrows to the one before and after it. Null leaves out or disables a button. */
@Composable
internal fun PeriodHeader(title: String, onPrevious: () -> Unit, onNext: (() -> Unit)?, onToday: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (onToday != null) TextButton(onToday) { Text(stringResource(R.string.gym_today)) }
        IconAction(R.drawable.ic_chevron_left, stringResource(R.string.gym_previous), onPrevious)
        IconAction(
            R.drawable.ic_chevron_right, stringResource(R.string.gym_next), onNext ?: {}, enabled = onNext != null,
        )
    }
}
