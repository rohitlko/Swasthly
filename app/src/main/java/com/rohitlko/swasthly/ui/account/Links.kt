package com.rohitlko.swasthly.ui.account

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.rohitlko.swasthly.R

/** The page is in `web/public/privacy.html`. */
private const val PRIVACY_POLICY = "https://swasthly.web.app/privacy"

@Composable
internal fun PrivacyPolicyButton() {
    val context = LocalContext.current
    TextButton({ context.openPrivacyPolicy() }) { Text(stringResource(R.string.privacy_policy)) }
}

internal fun Context.openPrivacyPolicy() = try {
    startActivity(Intent(Intent.ACTION_VIEW, PRIVACY_POLICY.toUri()))
} catch (_: ActivityNotFoundException) {
    // A phone without any browser: nothing to open it with.
}
