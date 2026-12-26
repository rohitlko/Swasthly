package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.CardTitle

/** Today's workout, shown on Home. */
@Composable
fun GymSection(onOpen: () -> Unit, viewModel: GymViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    TodayWorkoutCard(state, onOpen)
}

@Composable
fun TodayWorkoutCard(state: GymState, onOpen: () -> Unit) {
    val plan = state.plans[state.today]
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CardTitle(R.string.gym_home_title)
            when {
                state.isLoading || state.hasFailed -> GymNotShown(state.isLoading)
                plan == null || plan.isRest -> Text(
                    stringResource(if (plan == null) R.string.gym_home_nothing else R.string.gym_rest_text),
                    textAlign = TextAlign.Center,
                )
                else -> {
                    Text(
                        plan.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    BodyPartTags(plan.bodyParts)
                    WorkoutProgress(plan)
                }
            }
            FilledTonalButton(onOpen) {
                Text(stringResource(if (plan == null) R.string.gym_home_start else R.string.gym_home_open))
            }
        }
    }
}
