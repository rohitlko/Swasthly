package com.rohitlko.swasthly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.ui.account.PrivacyPolicyButton
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme

/** Why the app reads steps. Opened from Health Connect, also by someone who isn't logged in. */
class StepsReasonActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwasthlyTheme {
                AppPage(stringResource(R.string.steps_reason_title), onBack = ::finish) { innerPadding ->
                    Column(
                        Modifier
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RoundIcon(R.drawable.ic_habit_walk)
                        Text(stringResource(R.string.steps_reason_text))
                        PrivacyPolicyButton()
                    }
                }
            }
        }
    }
}
