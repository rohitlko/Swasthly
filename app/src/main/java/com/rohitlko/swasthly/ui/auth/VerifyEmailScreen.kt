package com.rohitlko.swasthly.ui.auth

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthUser

@Composable
fun VerifyEmailScreen(
    user: AuthUser,
    onDelete: () -> Unit,
    onLogOut: () -> Unit,
    // One per account, so logging in as someone else starts fresh.
    viewModel: VerifyEmailViewModel = hiltViewModel(key = "verify-${user.id}"),
) {
    val state = viewModel.state

    LifecycleResumeEffect(viewModel) {
        viewModel.checkQuietly()
        onPauseOrDispose { }
    }

    AuthFormLayout(title = R.string.verify_title) {
        Text(stringResource(R.string.verify_explanation, user.email), textAlign = TextAlign.Center)
        state.info?.let {
            Text(
                text = stringResource(it),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        FormError(state.error)
        SubmitButton(R.string.verify_done_button, state.isChecking, onClick = viewModel::checkNow)
        OutlinedButton(
            onClick = viewModel::resend,
            enabled = !state.isSending && state.resendInSeconds == 0,
        ) {
            Text(
                if (state.resendInSeconds > 0) {
                    stringResource(R.string.verify_resend_wait, state.resendInSeconds)
                } else {
                    stringResource(R.string.verify_resend)
                },
            )
        }
        TextButton(onClick = onLogOut) {
            Text(stringResource(R.string.logout_button))
        }
        TextButton(onDelete) { Text(stringResource(R.string.delete_title)) }
    }
}
