package com.rohitlko.swasthly.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.ui.components.IconAction
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.profile.text
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Everything about today, with the profile and account one tap away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    email: String,
    profile: Profile,
    onEditProfile: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDeleteAccount: () -> Unit,
    onLogOut: () -> Unit,
    cards: @Composable () -> Unit,
) {
    // Checked again whenever the app is opened.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    var showsAccount by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = profile.firstName?.let { stringResource(R.string.home_hello_name, it) }
                                ?: stringResource(R.string.home_hello),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = today.format(
                                DateTimeFormatter.ofPattern("EEEE, d MMMM", LocalConfiguration.current.locales[0]),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onOpenProgress) {
                        Icon(painterResource(R.drawable.ic_chart), contentDescription = null)
                        Text(stringResource(R.string.progress_title), Modifier.padding(start = 6.dp))
                    }
                    IconAction(R.drawable.ic_person, stringResource(R.string.home_account), { showsAccount = true })
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { cards() }
    }

    if (showsAccount) {
        ModalBottomSheet(
            onDismissRequest = { showsAccount = false },
            // Opens fully, so nothing is hidden below the edge.
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Account(
                email = email,
                profile = profile,
                onEditProfile = {
                    showsAccount = false
                    onEditProfile()
                },
                onOpenReminders = {
                    showsAccount = false
                    onOpenReminders()
                },
                onOpenPrivacy = {
                    showsAccount = false
                    onOpenPrivacy()
                },
                onDeleteAccount = {
                    showsAccount = false
                    onDeleteAccount()
                },
                onLogOut = onLogOut,
            )
        }
    }
}

@Composable
private fun Account(
    email: String,
    profile: Profile,
    onEditProfile: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDeleteAccount: () -> Unit,
    onLogOut: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        profile.firstName?.let {
            Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        Text(email, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.home_goal, stringResource(profile.goal.text())))
        Text(weightSummary(profile))
        Button(onEditProfile, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_edit_profile)) }
        FilledTonalButton(onOpenReminders, Modifier.fillMaxWidth()) { Text(stringResource(R.string.reminders_title)) }
        TextButton(onLogOut) { Text(stringResource(R.string.logout_button)) }
        HorizontalDivider()
        TextButton(onOpenPrivacy) { Text(stringResource(R.string.privacy_title)) }
        TextButton(onDeleteAccount) {
            Text(stringResource(R.string.delete_title), color = MaterialTheme.colorScheme.error)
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
