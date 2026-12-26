package com.rohitlko.swasthly.ui.gym

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.showWeight

internal val CardShape = RoundedCornerShape(20.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GymPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = { IconAction(R.drawable.ic_arrow_back, stringResource(R.string.profile_back), onBack) },
                actions = actions,
            )
        },
        bottomBar = bottomBar,
        content = content,
    )
}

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
internal fun GymCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    isHighlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.run { if (isHighlighted) primaryContainer else surfaceContainer },
        contentColor = MaterialTheme.colorScheme.run { if (isHighlighted) onPrimaryContainer else onSurface },
    )
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), CardShape, colors, content = content)
    } else {
        Card(onClick, modifier.fillMaxWidth(), shape = CardShape, colors = colors, content = content)
    }
}

@Composable
internal fun SectionTitle(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .padding(top = 12.dp)
            .semantics { heading() },
    )
}

/** Small labels such as "Chest" and "Biceps". */
@Composable
internal fun BodyPartTags(bodyParts: List<BodyPart>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        bodyParts.forEach { Tag(stringResource(it.text())) }
    }
}

@Composable
internal fun Tag(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
internal fun RoundIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
internal fun GymNotShown(isLoading: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isLoading) CircularProgressIndicator() else FormError(R.string.gym_error_load)
    }
}

/** For example "3 sets × 8–12 reps · 40 kg". */
@Composable
internal fun PlannedExercise.targetText(units: Units): String {
    val seconds = seconds
    val reps = reps
    val amount = when {
        seconds != null -> timeText(seconds)
        reps == null -> ""
        reps.first == reps.last -> stringResource(R.string.gym_reps, reps.first.toString())
        else -> stringResource(R.string.gym_reps, "${reps.first}–${reps.last}")
    }
    val target = if (sets == 1) amount else stringResource(R.string.gym_sets_of, sets, amount)
    val weight = weightKg?.let { "${showWeight(it, units)} ${stringResource(units.weightUnit())}" }
    return listOfNotNull(target, weight).joinToString(" · ")
}

/** For example "45 s", "10 min" or "1 min 30 s". */
@Composable
internal fun timeText(seconds: Int): String {
    val minutes = stringResource(R.string.gym_minutes, seconds / 60)
    val rest = stringResource(R.string.gym_seconds, seconds % 60)
    return if (seconds < 60) rest else if (seconds % 60 == 0) minutes else "$minutes $rest"
}

/** For example "10 reps at 40 kg". */
@Composable
internal fun LoggedSet.text(units: Units): String {
    val amount = seconds?.let { timeText(it) } ?: pluralStringResource(R.plurals.gym_rep_count, reps ?: 0, reps ?: 0)
    val weight = weightKg?.let { "${showWeight(it, units)} ${stringResource(units.weightUnit())}" } ?: return amount
    return stringResource(R.string.gym_at_weight, amount, weight)
}

/** For example "3 × 10 reps at 40 kg" or "10, 9, 8 reps at 40 kg". */
@Composable
internal fun List<LoggedSet>.summary(units: Units): String {
    val texts = map { it.text(units) }
    if (size > 1 && texts.distinct().size == 1) return "$size × ${texts.first()}"
    val hasOneWeight = map { it.weightKg }.distinct().size == 1
    if (size == 1 || !hasOneWeight || any { it.reps == null }) return texts.joinToString()
    return dropLast(1).joinToString("") { "${it.reps}, " } + texts.last()
}

@StringRes
internal fun Units.weightUnit(): Int = if (this == Units.Metric) R.string.unit_kg else R.string.unit_lb

/** Cardio is planned in minutes, holds in seconds. */
internal fun secondsToMinutes(seconds: Int): String = formatNumber(seconds / 60.0)

@StringRes
internal fun BodyPart.text(): Int = when (this) {
    BodyPart.Chest -> R.string.body_chest
    BodyPart.Back -> R.string.body_back
    BodyPart.Shoulders -> R.string.body_shoulders
    BodyPart.Biceps -> R.string.body_biceps
    BodyPart.Triceps -> R.string.body_triceps
    BodyPart.Forearms -> R.string.body_forearms
    BodyPart.Core -> R.string.body_core
    BodyPart.Legs -> R.string.body_legs
    BodyPart.Glutes -> R.string.body_glutes
    BodyPart.Calves -> R.string.body_calves
    BodyPart.FullBody -> R.string.body_full
    BodyPart.Cardio -> R.string.body_cardio
    BodyPart.Stretching -> R.string.body_stretching
}

@StringRes
internal fun Equipment.text(): Int = when (this) {
    Equipment.None -> R.string.equipment_none
    Equipment.Dumbbell -> R.string.equipment_dumbbell
    Equipment.Barbell -> R.string.equipment_barbell
    Equipment.Machine -> R.string.equipment_machine
    Equipment.Cable -> R.string.equipment_cable
    Equipment.Kettlebell -> R.string.equipment_kettlebell
    Equipment.Band -> R.string.equipment_band
    Equipment.Other -> R.string.equipment_other
}
