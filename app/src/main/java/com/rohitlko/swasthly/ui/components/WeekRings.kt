package com.rohitlko.swasthly.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.ui.gym.locale
import java.time.LocalDate
import java.time.format.TextStyle

/** The seven days up to the chosen one. Tapping one shows it. */
@Composable
internal fun WeekRings(
    shown: ShownDay,
    statusOf: (LocalDate) -> HabitDay,
    /** From 0 to 1. */
    progressOf: (LocalDate) -> Float,
    /** What a screen reader says after the date. */
    describe: @Composable (LocalDate) -> String?,
    onChoose: (LocalDate) -> Unit,
) = AnimatedContent(
    targetState = shown.day,
    transitionSpec = { slideInTime(isLater = targetState > initialState) },
    label = "week",
) { last ->
    Row(Modifier.fillMaxWidth()) {
        (6L downTo 0L).map(last::minusDays).forEach { day ->
            val spoken = listOfNotNull(dayTitle(day, shown.today), describe(day)).joinToString(": ")
            val isShown = day == shown.day
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (isShown) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                    .clickable(role = Role.Button) { onChoose(day) }
                    .semantics {
                        contentDescription = spoken
                        selected = isShown
                    }
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                TickMark(statusOf(day), Modifier.size(32.dp), progress = progressOf(day))
            }
        }
    }
}
