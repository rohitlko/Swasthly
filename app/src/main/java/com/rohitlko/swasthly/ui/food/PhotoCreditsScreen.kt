package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.food.FoodPhotos
import com.rohitlko.swasthly.data.food.PhotoCredit
import com.rohitlko.swasthly.domain.FoodPicture
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.progress.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


/** Who took the food photos. The licences ask for the name, the source and the licence. */
@Composable
fun PhotoCreditsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val credits by produceState(emptyList<PhotoCredit>()) {
        value = withContext(Dispatchers.IO) { FoodPhotos.credits(context) }
    }
    PhotoCreditsContent(credits, onBack)
}

@Composable
internal fun PhotoCreditsContent(credits: List<PhotoCredit>, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val open = { page: String ->
        try {
            uriHandler.openUri(page)
        } catch (_: IllegalArgumentException) {
            // The phone has no browser.
        }
    }
    AppPage(stringResource(R.string.photo_credits), onBack) { innerPadding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Muted(stringResource(R.string.photo_credits_text)) }
            items(credits, key = { it.id }) { CreditCard(it, open) }
        }
    }
}

@Composable
private fun CreditCard(credit: PhotoCredit, onOpen: (String) -> Unit) = AppCard {
    Row(
        Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodImage(FoodPicture("", photo = credit.id), 56.dp)
        Column(Modifier.weight(1f)) {
            Text(credit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Muted(stringResource(R.string.photo_by, credit.artist))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ onOpen(credit.page) }) { Text(stringResource(R.string.photo_source)) }
                val license = credit.licenseUrl
                if (license == null) {
                    Text(
                        credit.license,
                        Modifier.align(Alignment.CenterVertically),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TextButton({ onOpen(license) }) { Text(credit.license) }
                }
            }
        }
    }
}
