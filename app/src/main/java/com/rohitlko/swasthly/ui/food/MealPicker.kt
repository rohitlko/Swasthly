package com.rohitlko.swasthly.ui.food

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.domain.next

/** The four meals next to each other. */
@Composable
internal fun MealPicker(selected: Meal, onChange: (Meal) -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    val colors = MaterialTheme.colorScheme
    Meal.entries.forEach { meal ->
        val isSelected = meal == selected
        val background by animateColorAsState(if (isSelected) colors.primary else colors.surfaceContainer, label = "meal")
        val content by animateColorAsState(if (isSelected) colors.onPrimary else colors.onSurfaceVariant, label = "text")
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(background)
                .selectable(isSelected, role = Role.RadioButton) { onChange(meal) }
                .padding(horizontal = 2.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(meal.icon()), contentDescription = null, Modifier.size(22.dp), content)
            Text(
                stringResource(meal.text()),
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1,
                // Large text still has to fit into a quarter of the page.
                autoSize = TextAutoSize.StepBased(9.sp, MaterialTheme.typography.labelMedium.fontSize),
            )
        }
    }
}
