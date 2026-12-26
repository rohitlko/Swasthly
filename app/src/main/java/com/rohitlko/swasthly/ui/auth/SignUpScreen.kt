package com.rohitlko.swasthly.ui.auth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.account.PrivacyPolicyButton

@Composable
fun SignUpScreen(onGoToLogin: () -> Unit, viewModel: AuthViewModel = hiltViewModel()) {
    val state = viewModel.state
    val context = LocalContext.current

    AuthFormLayout(title = R.string.signup_title) {
        EmailField(state.email, viewModel::onEmailChange, state.emailError, enabled = !state.isBusy)
        PasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = R.string.password_label,
            error = state.passwordError,
            enabled = !state.isBusy,
            contentType = ContentType.NewPassword,
            imeAction = ImeAction.Next,
            hint = R.string.password_hint,
        )
        PasswordField(
            value = state.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChange,
            label = R.string.confirm_password_label,
            error = state.confirmPasswordError,
            enabled = !state.isBusy,
            contentType = ContentType.NewPassword,
            imeAction = ImeAction.Done,
            onDone = viewModel::signUp,
        )
        FormError(state.formError)
        Text(stringResource(R.string.signup_privacy), style = MaterialTheme.typography.bodySmall)
        PrivacyPolicyButton()
        SubmitButton(R.string.signup_button, state.isLoading, enabled = !state.isBusy, onClick = viewModel::signUp)
        GoogleButton(state.isGoogleLoading, enabled = !state.isBusy) { viewModel.continueWithGoogle(context) }
        TextButton(onClick = onGoToLogin, enabled = !state.isBusy) {
            Text(stringResource(R.string.signup_go_to_login))
        }
    }
}
