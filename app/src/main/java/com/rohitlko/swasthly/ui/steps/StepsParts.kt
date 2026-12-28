package com.rohitlko.swasthly.ui.steps

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.steps.STEPS_PERMISSIONS
import com.rohitlko.swasthly.data.steps.installHealthConnect
import com.rohitlko.swasthly.data.steps.openHealthConnect
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.SpacedCard
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.delay

@Composable
internal fun stepsNumber(steps: Int): String = stringResource(R.string.steps_number, steps)

/** Everything that leaves the app. */
class StepsLinks(
    val onConnect: () -> Unit,
    val onInstall: () -> Unit,
    val onOpenHealthConnect: () -> Unit,
)

@Composable
internal fun stepsLinks(viewModel: StepsViewModel): StepsLinks {
    val context = LocalContext.current
    val question = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onAnswer(it.containsAll(STEPS_PERMISSIONS))
    }
    return StepsLinks(
        onConnect = {
            viewModel.connect {
                try {
                    question.launch(STEPS_PERMISSIONS)
                } catch (_: ActivityNotFoundException) {
                    viewModel.onAnswer(isAllowed = false)
                }
            }
        },
        onInstall = context::installHealthConnect,
        onOpenHealthConnect = context::openHealthConnect,
    )
}

private const val FRESH_MILLIS = 60_000L

/** Health Connect gets new steps about once a minute. Nothing is read while the app is in the background. */
@Composable
internal fun KeepStepsFresh(viewModel: StepsViewModel) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, viewModel) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refresh()
                delay(FRESH_MILLIS)
            }
        }
    }
}

/** What to do to see steps: install Health Connect, or allow it. */
@Composable
internal fun ConnectSteps(
    state: StepsState,
    links: StepsLinks,
    /** Null on the page, which the user opened on purpose. */
    onNotNow: (() -> Unit)? = null,
) {
    val colors = (if (isDarkTheme()) DarkTiles else LightTiles).steps
    val needsInstall = state.access == StepsAccess.NeedsInstall
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_habit_walk), contentDescription = null, Modifier.size(28.dp), colors.content)
            CardTitle(R.string.steps_connect_title)
        }
        val text = when {
            needsInstall -> R.string.steps_install_text
            state.wasRefused -> R.string.steps_refused_text
            state.wasTakenBack -> R.string.steps_taken_back_text
            else -> R.string.steps_connect_text
        }
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            val button = ButtonDefaults.buttonColors(colors.content, colors.background)
            when {
                needsInstall -> Button(links.onInstall, colors = button) { Text(stringResource(R.string.steps_install)) }
                state.wasRefused -> Button(links.onOpenHealthConnect, colors = button) { Text(stringResource(R.string.steps_open)) }
                else -> Button(links.onConnect, colors = button) { Text(stringResource(R.string.steps_connect)) }
            }
            if (onNotNow != null) {
                TextButton(onNotNow) { Text(stringResource(R.string.steps_not_now), color = colors.content) }
            }
        }
    }
}

/** Connected, but no app has put any steps there. */
@Composable
internal fun NoStepsYet(state: StepsState, links: StepsLinks) = SpacedCard {
    CardTitle(R.string.steps_none_title)
    Text(
        stringResource(if (state.phoneCounts) R.string.steps_none_phone_counts else R.string.steps_none_needs_app),
        style = MaterialTheme.typography.bodyMedium,
    )
    TextButton(links.onOpenHealthConnect) { Text(stringResource(R.string.steps_open)) }
}
