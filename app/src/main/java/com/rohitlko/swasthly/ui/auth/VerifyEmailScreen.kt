package com.rohitlko.swasthly.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.shakeWhen
import kotlinx.coroutines.delay

@Composable
fun VerifyEmailScreen(
    user: AuthUser,
    onDelete: () -> Unit,
    onLogOut: () -> Unit,
    // One per account, so logging in as someone else starts fresh.
    viewModel: VerifyEmailViewModel = hiltViewModel(key = "verify-${user.id}"),
) {
    LifecycleResumeEffect(viewModel) {
        viewModel.checkQuietly()
        onPauseOrDispose { }
    }
    VerifyEmailContent(viewModel.state, user.email, viewModel::checkNow, viewModel::resend, onDelete, onLogOut)
}

@Composable
fun VerifyEmailContent(
    state: VerifyEmailState,
    email: String,
    onCheck: () -> Unit,
    onResend: () -> Unit,
    onDelete: () -> Unit,
    onLogOut: () -> Unit,
) = AuthFormLayout(title = R.string.verify_title) {
    RoundIcon(R.drawable.ic_mail, size = 96.dp)
    Text(boldPart(stringResource(R.string.verify_explanation, email), email), textAlign = TextAlign.Center)
    state.info?.let {
        Text(
            text = stringResource(it),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Box(Modifier.shakeWhen(state.error != null)) { FormError(state.error) }
    SubmitButton(R.string.verify_done_button, state.isChecking, onClick = onCheck)
    OutlinedButton(
        onClick = onResend,
        enabled = !state.isSending && state.resendInSeconds == 0,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        if (state.resendInSeconds > 0) {
            WaitRing(state.resendInSeconds / RESEND_WAIT_SECONDS.toFloat())
            Text(stringResource(R.string.verify_resend_wait, state.resendInSeconds), Modifier.padding(start = 10.dp))
        } else {
            Text(stringResource(R.string.verify_resend))
        }
    }
    TextButton(onLogOut) { Text(stringResource(R.string.logout_button)) }
    TextButton(onDelete) { Text(stringResource(R.string.delete_title)) }
}

/** Runs out while waiting. The seconds are written next to it. */
@Composable
private fun WaitRing(left: Float) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(18.dp)) {
        val line = 2.5.dp.toPx()
        val corner = Offset(line / 2, line / 2)
        val area = Size(size.width - line, size.height - line)
        drawArc(track, 0f, 360f, false, corner, area, style = Stroke(line))
        drawArc(color, -90f, 360f * left, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
    }
}

private const val CONFIRMED_MILLIS = 1_300L

/** A short tick after the email is confirmed. The app already loads behind it. */
@Composable
fun EmailConfirmedScreen(onDone: () -> Unit) {
    var isTicked by remember { mutableStateOf(false) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        isTicked = true
        delay(CONFIRMED_MILLIS)
        done()
    }
    AuthFormLayout(title = R.string.verify_confirmed) {
        TickMark(if (isTicked) HabitDay.Done else HabitDay.Missed, Modifier.size(96.dp))
    }
}
