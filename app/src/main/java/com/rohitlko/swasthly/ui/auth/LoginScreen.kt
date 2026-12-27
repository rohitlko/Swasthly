package com.rohitlko.swasthly.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.shakeWhen

@Composable
fun LoginScreen(
    onGoToSignUp: () -> Unit,
    onForgotPassword: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    LoginContent(
        state = viewModel.state,
        onEmail = viewModel::onEmailChange,
        onPassword = viewModel::onPasswordChange,
        onLogIn = viewModel::logIn,
        onGoogle = { viewModel.continueWithGoogle(context) },
        onGoToSignUp = onGoToSignUp,
        onForgotPassword = onForgotPassword,
    )
}

@Composable
fun LoginContent(
    state: AuthFormState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onLogIn: () -> Unit,
    onGoogle: () -> Unit,
    onGoToSignUp: () -> Unit,
    onForgotPassword: () -> Unit,
) = AuthFormLayout(title = R.string.login_title) {
    EmailField(state.email, onEmail, state.emailError, enabled = !state.isBusy)
    PasswordField(
        value = state.password,
        onValueChange = onPassword,
        label = R.string.password_label,
        error = state.passwordError,
        enabled = !state.isBusy,
        contentType = ContentType.Password,
        imeAction = ImeAction.Done,
        onDone = onLogIn,
    )
    TextButton(onForgotPassword, Modifier.align(Alignment.End), enabled = !state.isBusy) {
        Text(stringResource(R.string.login_forgot_password))
    }
    Box(Modifier.shakeWhen(state.formError != null)) { FormError(state.formError) }
    SubmitButton(R.string.login_button, state.isLoading, enabled = !state.isBusy, onClick = onLogIn)
    OrLine()
    GoogleButton(state.isGoogleLoading, enabled = !state.isBusy, onClick = onGoogle)
    TextButton(onGoToSignUp, enabled = !state.isBusy) { Text(stringResource(R.string.login_go_to_signup)) }
}
