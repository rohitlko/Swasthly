package com.rohitlko.swasthly.ui.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R

@Composable
fun LoginScreen(
    onGoToSignUp: () -> Unit,
    onForgotPassword: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state = viewModel.state

    AuthFormLayout(title = R.string.login_title) {
        EmailField(state.email, viewModel::onEmailChange, state.emailError, enabled = !state.isLoading)
        PasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = R.string.password_label,
            error = state.passwordError,
            enabled = !state.isLoading,
            contentType = ContentType.Password,
            imeAction = ImeAction.Done,
            onDone = viewModel::logIn,
        )
        FormError(state.formError)
        SubmitButton(R.string.login_button, state.isLoading, onClick = viewModel::logIn)
        TextButton(onClick = onForgotPassword, enabled = !state.isLoading) {
            Text(stringResource(R.string.login_forgot_password))
        }
        TextButton(onClick = onGoToSignUp, enabled = !state.isLoading) {
            Text(stringResource(R.string.login_go_to_signup))
        }
    }
}
