package com.rohitlko.swasthly.ui.gym

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.Equipment
import com.rohitlko.swasthly.domain.LoggedSet
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.theme.DarkBody
import com.rohitlko.swasthly.ui.theme.LightBody
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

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

/** Small labels such as "Chest" and "Biceps", each in the colour of its group. */
@Composable
internal fun BodyPartTags(bodyParts: List<BodyPart>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        bodyParts.forEach { part ->
            val colors = part.group().colors()
            Text(
                stringResource(part.text()),
                style = MaterialTheme.typography.labelMedium,
                color = colors.content,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.background)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** Parts that share a colour. */
internal enum class BodyGroup(@param:StringRes val text: Int) {
    Chest(R.string.body_chest),
    Back(R.string.body_back),
    Shoulders(R.string.body_shoulders),
    Arms(R.string.body_arms),
    Core(R.string.body_core),
    Legs(R.string.body_legs),
    Other(R.string.body_other),
}

internal fun BodyPart.group(): BodyGroup = when (this) {
    BodyPart.Chest -> BodyGroup.Chest
    BodyPart.Back -> BodyGroup.Back
    BodyPart.Shoulders -> BodyGroup.Shoulders
    BodyPart.Biceps, BodyPart.Triceps, BodyPart.Forearms -> BodyGroup.Arms
    BodyPart.Core -> BodyGroup.Core
    BodyPart.Legs, BodyPart.Glutes, BodyPart.Calves -> BodyGroup.Legs
    BodyPart.FullBody, BodyPart.Cardio, BodyPart.Stretching -> BodyGroup.Other
}

@Composable
internal fun BodyGroup.colors(): TileColors {
    val body = if (isDarkTheme()) DarkBody else LightBody
    return when (this) {
        BodyGroup.Chest -> body.chest
        BodyGroup.Back -> body.back
        BodyGroup.Shoulders -> body.shoulders
        BodyGroup.Arms -> body.arms
        BodyGroup.Core -> body.core
        BodyGroup.Legs -> body.legs
        BodyGroup.Other -> body.other
    }
}

/** Rounded, in the user's unit, without the unit. */
internal fun liftedNumber(kg: Double, units: Units): Int = (if (units == Units.Metric) kg else kgToPounds(kg)).roundToInt()

/** An exercise with its picture, as on every gym page. */
@Composable
internal fun RowScope.ExerciseSummary(
    pictures: List<String>,
    bodyPart: BodyPart,
    name: String,
    details: String,
    more: @Composable () -> Unit = {},
) {
    ExercisePicture(
        pictures,
        Modifier
            .size(88.dp)
            .clip(RoundedCornerShape(18.dp)),
    )
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(bodyPart.text()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = bodyPart.group().colors().content,
        )
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        more()
    }
}

/** One set as a small label. */
@Composable
internal fun SetChip(set: LoggedSet, units: Units) = Text(
    set.shortText(units),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier = Modifier
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer)
        .padding(horizontal = 10.dp, vertical = 4.dp),
)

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

/** Short enough for a chip: "10 × 40 kg", "12 reps" or "45 s". */
@Composable
internal fun LoggedSet.shortText(units: Units): String {
    val weight = weightKg?.let { "${showWeight(it, units)} ${stringResource(units.weightUnit())}" }
    val reps = reps
    return when {
        seconds != null || reps == null || weight == null -> text(units)
        else -> stringResource(R.string.gym_set_short, reps, weight)
    }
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
