package com.rohitlko.swasthly.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.AuthFormLayout
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton

/** Health data may only be saved after the user actively agreed. Saying no must be just as easy. */
@Composable
fun ConsentScreen(hasFailed: Boolean, onAgree: () -> Unit, onDelete: () -> Unit, onLogOut: () -> Unit) {
    AuthFormLayout(title = R.string.consent_title) {
        listOf(R.string.consent_what, R.string.consent_where, R.string.consent_never, R.string.consent_change).forEach {
            Text(stringResource(it), Modifier.fillMaxWidth())
        }
        PrivacyPolicyButton()
        FormError(R.string.error_save.takeIf { hasFailed })
        SubmitButton(R.string.consent_agree, isLoading = false, onClick = onAgree)
        TextButton(onLogOut) { Text(stringResource(R.string.consent_log_out)) }
        TextButton(onDelete) { Text(stringResource(R.string.delete_title)) }
    }
}
