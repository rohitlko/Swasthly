package com.rohitlko.swasthly.ui.account

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.AuthFormLayout
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.SubmitButton
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme

/** Health data may only be saved after the user actively agreed. Saying no must be just as easy. */
@Composable
fun ConsentScreen(hasFailed: Boolean, onAgree: (sendsCrashReports: Boolean) -> Unit, onDelete: () -> Unit, onLogOut: () -> Unit) {
    // A separate choice, and never chosen for the user.
    var sendsCrashReports by rememberSaveable { mutableStateOf(false) }
    AuthFormLayout(title = R.string.consent_title) {
        val tiles = if (isDarkTheme()) DarkTiles else LightTiles
        Point(R.drawable.ic_habit_heart, R.string.consent_what, tiles.weight)
        Point(R.drawable.ic_lock, R.string.consent_where, tiles.water)
        Point(R.drawable.ic_check, R.string.consent_never, tiles.workout)
        Point(R.drawable.ic_delete, R.string.consent_change, tiles.habits)
        Row(
            modifier = Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .clip(CardShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
                .toggleable(sendsCrashReports, role = Role.Checkbox, onValueChange = { sendsCrashReports = it })
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(sendsCrashReports, onCheckedChange = null)
            Text(stringResource(R.string.consent_crashes), Modifier.weight(1f))
        }
        PrivacyPolicyButton()
        FormError(R.string.error_save.takeIf { hasFailed })
        SubmitButton(R.string.consent_agree, isLoading = false, onClick = { onAgree(sendsCrashReports) })
        TextButton(onLogOut) { Text(stringResource(R.string.consent_log_out)) }
        TextButton(onDelete) { Text(stringResource(R.string.delete_title)) }
    }
}

@Composable
private fun Point(@DrawableRes icon: Int, @StringRes text: Int, colors: TileColors) = Row(
    Modifier
        .fillMaxWidth()
        .clip(CardShape)
        .background(colors.background)
        .padding(16.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(28.dp), colors.content)
    Text(stringResource(text), Modifier.weight(1f))
}
