package com.rohitlko.swasthly.ui.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current

    AuthFormLayout(title = R.string.login_title) {
        EmailField(state.email, viewModel::onEmailChange, state.emailError, enabled = !state.isBusy)
        PasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = R.string.password_label,
            error = state.passwordError,
            enabled = !state.isBusy,
            contentType = ContentType.Password,
            imeAction = ImeAction.Done,
            onDone = viewModel::logIn,
        )
        FormError(state.formError)
        SubmitButton(R.string.login_button, state.isLoading, enabled = !state.isBusy, onClick = viewModel::logIn)
        GoogleButton(state.isGoogleLoading, enabled = !state.isBusy) { viewModel.continueWithGoogle(context) }
        TextButton(onClick = onForgotPassword, enabled = !state.isBusy) {
            Text(stringResource(R.string.login_forgot_password))
        }
        TextButton(onClick = onGoToSignUp, enabled = !state.isBusy) {
            Text(stringResource(R.string.login_go_to_signup))
        }
    }
}
