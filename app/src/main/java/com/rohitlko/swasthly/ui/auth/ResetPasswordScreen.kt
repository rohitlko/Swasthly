package com.rohitlko.swasthly.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.components.shakeWhen

@Composable
fun ResetPasswordScreen(onGoToLogin: () -> Unit, viewModel: ResetPasswordViewModel = hiltViewModel()) =
    ResetPasswordContent(viewModel.state, viewModel::onEmailChange, viewModel::sendLink, onGoToLogin)

@Composable
fun ResetPasswordContent(state: ResetPasswordState, onEmail: (String) -> Unit, onSend: () -> Unit, onGoToLogin: () -> Unit) =
    AuthFormLayout(title = R.string.reset_title) {
        RoundIcon(if (state.isSent) R.drawable.ic_mail else R.drawable.ic_lock, size = 96.dp)
        if (state.isSent) {
            Text(boldPart(stringResource(R.string.reset_sent, state.email), state.email), textAlign = TextAlign.Center)
            SubmitButton(R.string.back_to_login, isLoading = false, onClick = onGoToLogin)
        } else {
            Text(stringResource(R.string.reset_explanation), textAlign = TextAlign.Center)
            EmailField(
                value = state.email,
                onValueChange = onEmail,
                error = state.emailError,
                enabled = !state.isLoading,
                imeAction = ImeAction.Done,
                onDone = onSend,
            )
            Box(Modifier.shakeWhen(state.formError != null)) { FormError(state.formError) }
            SubmitButton(R.string.reset_button, state.isLoading, onClick = onSend)
            TextButton(onGoToLogin, enabled = !state.isLoading) { Text(stringResource(R.string.back_to_login)) }
        }
    }
