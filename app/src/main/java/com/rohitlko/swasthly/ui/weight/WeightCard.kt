package com.rohitlko.swasthly.ui.weight

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WeightEnds
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.hasReachedTarget
import com.rohitlko.swasthly.domain.wayToGoal
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.components.pulseWhenGrowing
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.LightHero
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Asks for today's weight on top of any page: from the reminder and the + button. */
@Composable
fun WeighIn(profile: Profile, onClose: () -> Unit, viewModel: WeightViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refreshDay() }
    // Waits for the earlier weights, so the ruler starts from the right number.
    if (state.isLoading) return
    if (state.entries == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    WeightSheet(
        title = stringResource(R.string.weight_dialog_title),
        startKg = state.latest?.weightKg ?: profile.weightKg,
        units = profile.units,
        onSave = { viewModel.save(it, profile) },
        onRemove = viewModel::removeToday.takeIf { state.isDoneToday },
        onClose = onClose,
    )
}

/** The newest weigh-in and the way to the target, at the top of the weight page. */
@Composable
fun WeightCard(state: WeightState, first: WeightEntry?, profile: Profile, onAdd: () -> Unit, onEditProfile: () -> Unit) {
    val units = profile.units
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(heroBrush())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            if (state.entries == null) {
                if (state.isLoading) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        Alignment.Center,
                    ) { CircularProgressIndicator(color = Color.White) }
                } else {
                    Text(stringResource(R.string.weight_error_load))
                }
                return@CompositionLocalProvider
            }
            val latest = state.latest
            if (latest == null) {
                Text(stringResource(R.string.weight_first), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.weight_empty))
            } else {
                Newest(state, latest, units)
                // From the weight above, so the numbers on this card always add up.
                val now = profile.copy(weightKg = latest.weightKg)
                val way = first?.let { wayToGoal(now, WeightEnds(it, latest), state.today) }
                if (way != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) { WayToTarget(way, units, showsNow = false) }
                }
                if (profile.hasReachedTarget(latest.weightKg)) {
                    Text(stringResource(R.string.weight_target_reached))
                    OutlinedButton(
                        onEditProfile,
                        Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    ) { Text(stringResource(R.string.weight_new_goal)) }
                }
            }
            Button(
                onAdd,
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(Color.White, LightHero.bottom),
            ) { Text(stringResource(if (state.isDoneToday) R.string.weight_change else R.string.weight_add)) }
        }
    }
}

@Composable
private fun Newest(state: WeightState, latest: WeightEntry, units: Units) = Column {
    Text(
        if (state.isDoneToday) stringResource(R.string.day_today) else stringResource(R.string.weight_last, dayText(latest.day)),
        style = MaterialTheme.typography.titleSmall,
    )
    // Tenths, so it can count to a weight such as 69.4.
    val tenths = (shownWeight(latest.weightKg, units) * 10).roundToInt()
    val shown = weightText(formatNumber(countingTo(tenths) / 10.0), units)
    Text(
        shown,
        Modifier.pulseWhenGrowing(if (state.isDoneToday) 1 else 0, 1.08f, TransformOrigin(0f, 0.5f)),
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
    )
    state.entries?.getOrNull(1)?.let { Text(changeText(latest, it, units), style = MaterialTheme.typography.bodyMedium) }
}

/** The number on the screen, rounded in the same way. */
internal fun shownWeight(kg: Double, units: Units): Double = parseNumber(showWeight(kg, units)) ?: 0.0

/** Compares the numbers as shown, so the difference always adds up on screen. */
@Composable
private fun changeText(latest: WeightEntry, earlier: WeightEntry, units: Units): String {
    val amount = formatNumber((shownWeight(latest.weightKg, units) - shownWeight(earlier.weightKg, units)).absoluteValue)
    val day = dayText(earlier.day)
    return when {
        amount == "0" -> stringResource(R.string.weight_same, day)
        latest.weightKg < earlier.weightKg -> stringResource(R.string.weight_less, weightText(amount, units), day)
        else -> stringResource(R.string.weight_more, weightText(amount, units), day)
    }
}

@Composable
internal fun weightText(number: String, units: Units) = "$number ${stringResource(unitName(units))}"

private fun unitName(units: Units) = if (units == Units.Metric) R.string.unit_kg else R.string.unit_lb

@Composable
internal fun dayText(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("EEE, d MMM", LocalConfiguration.current.locales[0]))
