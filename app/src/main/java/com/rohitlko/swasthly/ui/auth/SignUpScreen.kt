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
fun SignUpScreen(onGoToLogin: () -> Unit, viewModel: AuthViewModel = hiltViewModel()) {
    val state = viewModel.state

    AuthFormLayout(title = R.string.signup_title) {
        EmailField(state.email, viewModel::onEmailChange, state.emailError, enabled = !state.isLoading)
        PasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = R.string.password_label,
            error = state.passwordError,
            enabled = !state.isLoading,
            contentType = ContentType.NewPassword,
            imeAction = ImeAction.Next,
            hint = R.string.password_hint,
        )
        PasswordField(
            value = state.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChange,
            label = R.string.confirm_password_label,
            error = state.confirmPasswordError,
            enabled = !state.isLoading,
            contentType = ContentType.NewPassword,
            imeAction = ImeAction.Done,
            onDone = viewModel::signUp,
        )
        FormError(state.formError)
        SubmitButton(R.string.signup_button, state.isLoading, onClick = viewModel::signUp)
        TextButton(onClick = onGoToLogin, enabled = !state.isLoading) {
            Text(stringResource(R.string.signup_go_to_login))
        }
    }
}
