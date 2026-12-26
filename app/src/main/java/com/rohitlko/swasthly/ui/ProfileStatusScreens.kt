package com.rohitlko.swasthly.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.AuthFormLayout
import com.rohitlko.swasthly.ui.auth.SubmitButton

@Composable
fun LoadingScreen() {
    Scaffold { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

/** Leaving this screen isn't possible: stopping halfway would leave data behind. */
@Composable
fun DeletingAccountScreen() {
    AuthFormLayout(title = R.string.delete_running_title) {
        CircularProgressIndicator()
        Text(stringResource(R.string.delete_running_text), textAlign = TextAlign.Center)
    }
}

/** How deleting the account went. */
@Composable
fun DeletionResultDialog(isDone: Boolean, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(stringResource(if (isDone) R.string.delete_done_title else R.string.delete_failed_title))
        },
        text = { Text(stringResource(if (isDone) R.string.delete_done_text else R.string.delete_failed_text)) },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
fun ProfileUnavailableScreen(isOffline: Boolean, onRetry: () -> Unit, onLogOut: () -> Unit) {
    AuthFormLayout(title = R.string.profile_unavailable_title) {
        Text(
            text = stringResource(
                if (isOffline) R.string.profile_unavailable_offline else R.string.profile_unavailable_error,
            ),
            textAlign = TextAlign.Center,
        )
        SubmitButton(R.string.try_again, isLoading = false, onClick = onRetry)
        TextButton(onClick = onLogOut) { Text(stringResource(R.string.logout_button)) }
    }
}
