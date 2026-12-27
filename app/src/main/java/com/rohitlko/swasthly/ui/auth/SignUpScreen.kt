package com.rohitlko.swasthly.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.account.PrivacyPolicyButton
import com.rohitlko.swasthly.ui.components.shakeWhen

@Composable
fun SignUpScreen(onGoToLogin: () -> Unit, viewModel: AuthViewModel = hiltViewModel()) {
    val context = LocalContext.current
    SignUpContent(
        state = viewModel.state,
        onEmail = viewModel::onEmailChange,
        onPassword = viewModel::onPasswordChange,
        onConfirmPassword = viewModel::onConfirmPasswordChange,
        onSignUp = viewModel::signUp,
        onGoogle = { viewModel.continueWithGoogle(context) },
        onGoToLogin = onGoToLogin,
    )
}

@Composable
fun SignUpContent(
    state: AuthFormState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onConfirmPassword: (String) -> Unit,
    onSignUp: () -> Unit,
    onGoogle: () -> Unit,
    onGoToLogin: () -> Unit,
) = AuthFormLayout(title = R.string.signup_title) {
    EmailField(state.email, onEmail, state.emailError, enabled = !state.isBusy)
    PasswordField(
        value = state.password,
        onValueChange = onPassword,
        label = R.string.password_label,
        error = state.passwordError,
        enabled = !state.isBusy,
        contentType = ContentType.NewPassword,
        imeAction = ImeAction.Next,
        rule = R.string.password_hint,
        isRuleMet = state.password.length >= MIN_PASSWORD_LENGTH,
    )
    PasswordField(
        value = state.confirmPassword,
        onValueChange = onConfirmPassword,
        label = R.string.confirm_password_label,
        error = state.confirmPasswordError,
        enabled = !state.isBusy,
        contentType = ContentType.NewPassword,
        imeAction = ImeAction.Done,
        rule = R.string.password_match,
        isRuleMet = state.password.isNotEmpty() && state.password == state.confirmPassword,
        onDone = onSignUp,
    )
    Box(Modifier.shakeWhen(state.formError != null)) { FormError(state.formError) }
    Text(
        stringResource(R.string.signup_privacy),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PrivacyPolicyButton()
    SubmitButton(R.string.signup_button, state.isLoading, enabled = !state.isBusy, onClick = onSignUp)
    OrLine()
    GoogleButton(state.isGoogleLoading, enabled = !state.isBusy, onClick = onGoogle)
    TextButton(onGoToLogin, enabled = !state.isBusy) { Text(stringResource(R.string.signup_go_to_login)) }
}
