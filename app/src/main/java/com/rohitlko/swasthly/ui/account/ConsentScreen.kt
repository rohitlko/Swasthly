package com.rohitlko.swasthly.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.AuthFormLayout
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.SpacedCard

/** Health data may only be saved after the user actively agreed. Saying no must be just as easy. */
@Composable
fun ConsentScreen(hasFailed: Boolean, onAgree: (sendsCrashReports: Boolean) -> Unit, onDelete: () -> Unit, onLogOut: () -> Unit) {
    // A separate choice, and never chosen for the user.
    var sendsCrashReports by rememberSaveable { mutableStateOf(false) }
    AuthFormLayout(title = R.string.consent_title) {
        SpacedCard {
            listOf(
                R.string.consent_what, R.string.consent_where, R.string.consent_never, R.string.consent_change,
            ).forEach {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(it))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(sendsCrashReports, role = Role.Checkbox, onValueChange = { sendsCrashReports = it })
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(sendsCrashReports, onCheckedChange = null)
            Text(stringResource(R.string.consent_crashes), Modifier.weight(1f))
        }
        PrivacyPolicyButton()
        FormError(R.string.error_save.takeIf { hasFailed })
        SubmitButton(R.string.consent_agree, isLoading = false, onClick = { onAgree(sendsCrashReports) })
        TextButton(onLogOut) { Text(stringResource(R.string.consent_log_out)) }
        TextButton(onDelete) { Text(stringResource(R.string.delete_title)) }
    }
}
