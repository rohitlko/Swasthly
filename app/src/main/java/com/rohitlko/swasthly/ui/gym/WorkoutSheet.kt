package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.bodyParts

/** Choose one of the user's workouts, or a rest day (null). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutSheet(
    workouts: List<Workout>,
    onChoose: (Workout?) -> Unit,
    /** Null if there's nothing to go back to. */
    onFollowPlan: (() -> Unit)?,
    onOpenPlan: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.gym_choose_workout),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            workouts.forEach { workout ->
                val parts = workout.exercises.bodyParts().map { stringResource(it.text()) }.joinToString()
                SheetRow(workout.name, parts) { onChoose(workout) }
            }
            SheetRow(stringResource(R.string.gym_rest_title), stringResource(R.string.gym_rest_choice)) {
                onChoose(null)
            }
            if (onFollowPlan != null) {
                SheetRow(
                    stringResource(R.string.gym_follow_plan),
                    stringResource(R.string.gym_follow_plan_text),
                    onFollowPlan,
                )
            }
            if (onOpenPlan != null) {
                SheetRow(
                    stringResource(R.string.gym_more_workouts),
                    stringResource(R.string.gym_more_workouts_text),
                    onOpenPlan,
                )
            }
        }
    }
}

@Composable
private fun SheetRow(title: String, details: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
