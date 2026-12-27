package com.rohitlko.swasthly.ui.account

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.DrawnTick
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.HeroMint
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.launch

private const val FILE_NAME = "swasthly-data.json"

@Composable
fun PrivacyScreen(onDeleteAccount: () -> Unit, onBack: () -> Unit, viewModel: PrivacyViewModel = hiltViewModel()) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        viewModel.onPlacePicked(it?.toString())
    }
    LaunchedEffect(viewModel.state.download) {
        if (viewModel.state.download != Download.Loaded) return@LaunchedEffect
        try {
            picker.launch(FILE_NAME)
            viewModel.onPickerOpened()
        } catch (_: ActivityNotFoundException) {
            viewModel.onPickerMissing()
        }
    }
    PrivacyContent(viewModel.state, viewModel::setCrashReports, viewModel::download, onDeleteAccount, onBack)
}

@Composable
fun PrivacyContent(
    state: PrivacyState,
    onCrashReports: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit,
) = AppPage(stringResource(R.string.privacy_title), onBack) { innerPadding ->
    Box(
        Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = 480.dp)
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val tiles = if (isDarkTheme()) DarkTiles else LightTiles
            Entering(0) { YourData() }
            Entering(1) { DownloadCard(state, tiles.water, onDownload) }
            Entering(2) { CrashCard(state.sendsCrashReports, tiles.weight, onCrashReports) }
            Entering(3) {
                val context = LocalContext.current
                val scheme = MaterialTheme.colorScheme
                AppCard {
                    LinkLine(R.drawable.ic_lock, R.string.privacy_policy, scheme.primary) { context.openPrivacyPolicy() }
                    LinkLine(R.drawable.ic_delete, R.string.delete_title, scheme.error, onDeleteAccount)
                }
            }
        }
    }
}

@Composable
private fun YourData() = Column(
    Modifier
        .fillMaxWidth()
        .clip(CardShape)
        .background(heroBrush())
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_lock),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(12.dp),
            )
            Text(
                stringResource(R.string.privacy_yours),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        listOf(R.string.consent_where, R.string.consent_never, R.string.privacy_control).forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp), HeroMint)
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DownloadCard(state: PrivacyState, colors: TileColors, onDownload: () -> Unit) =
    ColoredCard(R.drawable.ic_download, R.string.download_title, colors) {
        Text(stringResource(R.string.download_text))
        Button(
            onDownload,
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            enabled = !state.isBusy,
            colors = ButtonDefaults.buttonColors(colors.content, colors.background),
        ) {
            if (state.isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = colors.content, strokeWidth = 2.dp)
            Text(
                stringResource(if (state.isBusy) R.string.download_busy else R.string.download_button),
                Modifier.padding(start = if (state.isBusy) 10.dp else 0.dp),
            )
        }
        if (state.download == Download.Saved) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                DrawnTick(Modifier.size(28.dp))
                Text(
                    stringResource(R.string.download_saved),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        FormError(R.string.download_failed.takeIf { state.download == Download.Failed })
    }

/** In its colour while it's on, and pale while it's off. */
@Composable
private fun CrashCard(isOn: Boolean, colors: TileColors, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(if (isOn) colors.background else scheme.surfaceContainer, tween(350), label = "background")
    val content by animateColorAsState(if (isOn) colors.content else scheme.onSurfaceVariant, tween(350), label = "icon")
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(isOn, role = Role.Switch, onValueChange = onChange),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_info), contentDescription = null, Modifier.size(28.dp), content)
            CardTitle(R.string.crash_title, Modifier.weight(1f))
            Switch(
                isOn, onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.content, checkedThumbColor = colors.background),
            )
        }
        Text(stringResource(R.string.crash_text))
        val state = stringResource(if (isOpen) R.string.food_unfolded else R.string.food_folded)
        TextButton(
            { isOpen = !isOpen },
            Modifier.semantics { stateDescription = state },
            colors = ButtonDefaults.textButtonColors(contentColor = content),
        ) {
            val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "turn")
            Text(stringResource(R.string.crash_details))
            Icon(
                painterResource(R.drawable.ic_arrow_down), contentDescription = null,
                Modifier
                    .padding(start = 6.dp)
                    .size(20.dp)
                    .rotate(turn),
            )
        }
        AnimatedVisibility(isOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.crash_sent, R.string.crash_never, R.string.crash_where).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ColoredCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    colors: TileColors,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .clip(CardShape)
        .background(colors.background)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(28.dp), colors.content)
        CardTitle(title, Modifier.weight(1f))
    }
    content()
}

@Composable
private fun LinkLine(@DrawableRes icon: Int, @StringRes text: Int, color: Color, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 60.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), color)
    Text(stringResource(text), Modifier.weight(1f))
    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
