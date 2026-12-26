package com.rohitlko.swasthly.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R

internal val CardShape = RoundedCornerShape(20.dp)

@Composable
internal fun IconAction(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(painterResource(icon), description) }
}

@Composable
internal fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    isHighlighted: Boolean = false,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.run { if (isHighlighted) primaryContainer else surfaceContainer },
        contentColor = MaterialTheme.colorScheme.run { if (isHighlighted) onPrimaryContainer else onSurface },
    )
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), CardShape, colors, content = content)
    } else {
        Card(onClick, modifier.fillMaxWidth(), enabled, shape = CardShape, colors = colors, content = content)
    }
}

/** A card with some space around and between what's in it. */
@Composable
internal fun SpacedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = AppCard(modifier) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** For a card that opens a page: the arrow shows that it can be tapped. */
@Composable
internal fun OpeningCardTitle(@StringRes text: Int) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CardTitle(text, Modifier.padding(horizontal = 28.dp))
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

/** The name of a card on the Today screen. */
@Composable
internal fun CardTitle(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.semantics { heading() },
    )
}
