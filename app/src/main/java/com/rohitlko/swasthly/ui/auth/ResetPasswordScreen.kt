package com.rohitlko.swasthly.ui.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R

@Composable
fun ResetPasswordScreen(
    onGoToLogin: () -> Unit,
    viewModel: ResetPasswordViewModel = hiltViewModel(),
) {
    val state = viewModel.state

    AuthFormLayout(title = R.string.reset_title) {
        if (state.isSent) {
            Text(stringResource(R.string.reset_sent, state.email), textAlign = TextAlign.Center)
            SubmitButton(R.string.back_to_login, isLoading = false, onClick = onGoToLogin)
        } else {
            Text(stringResource(R.string.reset_explanation), textAlign = TextAlign.Center)
            EmailField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                error = state.emailError,
                enabled = !state.isLoading,
                imeAction = ImeAction.Done,
                onDone = viewModel::sendLink,
            )
            FormError(state.formError)
            SubmitButton(R.string.reset_button, state.isLoading, onClick = viewModel::sendLink)
            TextButton(onClick = onGoToLogin, enabled = !state.isLoading) {
                Text(stringResource(R.string.back_to_login))
            }
        }
    }
}
