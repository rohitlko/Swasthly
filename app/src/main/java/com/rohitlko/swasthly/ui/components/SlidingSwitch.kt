package com.rohitlko.swasthly.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Two or three choices next to each other. The coloured part slides to the chosen one. */
@Composable
internal fun SlidingSwitch(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Where the coloured part is, if something else moves it, such as pages that can be swiped. */
    position: (() -> Float)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val glided by animateFloatAsState(selected.toFloat(), spring(0.75f, Spring.StiffnessMediumLow), label = "switch")
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surfaceContainerHigh)
            .drawBehind {
                val gap = 4.dp.toPx()
                val width = size.width / options.size
                val place = position?.invoke() ?: glided
                val left = width * if (isRightToLeft) options.lastIndex - place else place
                drawRoundRect(
                    scheme.primary, Offset(left + gap, gap), Size(width - 2 * gap, size.height - 2 * gap), CornerRadius(20.dp.toPx()),
                )
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, text ->
            val color by animateColorAsState(if (index == selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "text")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .selectable(index == selected, role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text, color = color, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
        }
    }
}
