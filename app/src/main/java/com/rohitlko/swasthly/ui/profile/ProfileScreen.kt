package com.rohitlko.swasthly.ui.profile

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.home.Initial
import com.rohitlko.swasthly.ui.weight.weightText


/** Who is logged in, with the settings of the app. */
@Composable
fun ProfileScreen(
    email: String,
    profile: Profile,
    onEdit: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenPhotoCredits: () -> Unit,
    onDeleteAccount: () -> Unit,
    onLogOut: () -> Unit,
    onBack: () -> Unit,
) = AppPage(stringResource(R.string.profile_title_page), onBack) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Initial(profile.firstName, 88.dp)
            profile.firstName?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(email, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        AppCard {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Fact(R.string.profile_fact_goal, stringResource(profile.goal.text()))
                Fact(R.string.profile_fact_weight, weightText(showWeight(profile.weightKg, profile.units), profile.units))
                profile.targetWeightKg?.let {
                    Fact(R.string.profile_fact_target, weightText(showWeight(it, profile.units), profile.units))
                }
            }
        }
        AppCard {
            Line(R.drawable.ic_edit, R.string.home_edit_profile, onEdit)
            Line(R.drawable.ic_habit_alarm, R.string.reminders_title, onOpenReminders)
            Line(R.drawable.ic_lock, R.string.privacy_title, onOpenPrivacy)
            Line(R.drawable.ic_camera, R.string.photo_credits, onOpenPhotoCredits)
        }
        AppCard {
            Line(R.drawable.ic_logout, R.string.logout_button, onLogOut, opensPage = false)
            Line(R.drawable.ic_delete, R.string.delete_title, onDeleteAccount, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RowScope.Fact(@StringRes name: Int, value: String) = Column(
    Modifier
        .weight(1f)
        // Read out as one item.
        .semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(name),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Line(
    @DrawableRes icon: Int,
    @StringRes text: Int,
    onClick: () -> Unit,
    color: Color = MaterialTheme.colorScheme.onSurface,
    opensPage: Boolean = true,
) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 56.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(painterResource(icon), contentDescription = null, tint = color)
    Text(stringResource(text), Modifier.weight(1f), color = color)
    if (opensPage) {
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
