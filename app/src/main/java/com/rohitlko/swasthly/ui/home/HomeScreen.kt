package com.rohitlko.swasthly.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.profile.text
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import java.time.LocalDate

@Composable
fun HomeScreen(
    email: String,
    profile: Profile,
    onEditProfile: () -> Unit,
    onLogOut: () -> Unit,
    /** Shown below the calorie target. */
    cards: @Composable () -> Unit = {},
) {
    // Checked again whenever the app is opened, so a birthday updates the target.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    val plan = remember(profile, today) { calculateCaloriePlan(profile, today) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = profile.firstName?.let { stringResource(R.string.home_hello_name, it) }
                    ?: stringResource(R.string.home_hello),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            CalorieTargetCard(plan, profile.goal, profile.units)
            cards()
            Text(
                text = stringResource(R.string.home_goal, stringResource(profile.goal.text())),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(weightSummary(profile))
            Button(onClick = onEditProfile) { Text(stringResource(R.string.home_edit_profile)) }
            TextButton(onClick = onLogOut) { Text(stringResource(R.string.logout_button)) }
            Text(email, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun weightSummary(profile: Profile): String {
    val unit = stringResource(if (profile.units == Units.Metric) R.string.unit_kg else R.string.unit_lb)
    val now = "${showWeight(profile.weightKg, profile.units)} $unit"
    val target = profile.targetWeightKg?.let { "${showWeight(it, profile.units)} $unit" }
        ?: return stringResource(R.string.home_weight, now)
    return stringResource(R.string.home_weight_and_target, now, target)
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SwasthlyTheme {
        HomeScreen(
            email = "you@example.com",
            profile = Profile(
                firstName = "Asha",
                birthDate = LocalDate.of(1990, 5, 31),
                sex = Sex.Female,
                heightCm = 165.0,
                weightKg = 70.0,
                activityLevel = ActivityLevel.Light,
                goal = Goal.Lose,
                targetWeightKg = 62.0,
                weeklyPaceKg = 0.5,
                units = Units.Metric,
            ),
            onEditProfile = {},
            onLogOut = {},
        )
    }
}
