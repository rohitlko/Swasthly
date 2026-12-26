package com.rohitlko.swasthly.ui.account

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.SpacedCard

private const val FILE_NAME = "swasthly-data.json"

@Composable
fun PrivacyScreen(onBack: () -> Unit, viewModel: PrivacyViewModel = hiltViewModel()) {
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
    PrivacyContent(viewModel.state, viewModel::setCrashReports, viewModel::download, onBack)
}

@Composable
fun PrivacyContent(
    state: PrivacyState,
    onCrashReports: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onBack: () -> Unit,
) = AppPage(stringResource(R.string.privacy_title), onBack) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SpacedCard {
            CardTitle(R.string.download_title)
            Text(stringResource(R.string.download_text))
            FilledTonalButton(onDownload, enabled = !state.isBusy) {
                Text(stringResource(if (state.isBusy) R.string.download_busy else R.string.download_button))
            }
            if (state.download == Download.Saved) {
                Text(
                    stringResource(R.string.download_saved),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            FormError(R.string.download_failed.takeIf { state.download == Download.Failed })
        }
        SpacedCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(state.sendsCrashReports, role = Role.Switch, onValueChange = onCrashReports),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardTitle(R.string.crash_title, Modifier.weight(1f))
                Switch(state.sendsCrashReports, onCheckedChange = null)
            }
            Text(stringResource(R.string.crash_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PrivacyPolicyButton()
    }
}
