package com.rohitlko.swasthly.ui.progress

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.DayShare
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.shareIn
import com.rohitlko.swasthly.domain.trend
import com.rohitlko.swasthly.domain.trendChangeKg
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.HeroRing
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.profile.formatNumber
import com.rohitlko.swasthly.ui.profile.kgToPounds
import com.rohitlko.swasthly.ui.theme.HeroMint
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/** A period at a glance. Facts only: a score would make a rest day look like a failure. */
internal data class Overview(
    val period: ProgressPeriod,
    /** Days with anything logged. Null if a part couldn't be loaded, because the number would be too low. */
    val loggedDays: Int?,
    /** Without the future. */
    val days: Int,
    val weightChangeKg: Double?,
    val workouts: Int?,
    val habits: DayShare?,
)

/** Null until everything is loaded, so the numbers don't jump. */
internal fun ProgressState.overview(): Overview? {
    if (listOf(weights, food, workouts, water, habits).any { it is Load.Loading }) return null
    val dates = period.dates
    val today = period.today
    val weights = weights.dataOrNull()
    val food = food.dataOrNull()
    val workouts = workouts.dataOrNull()?.filter { it.isDone }
    val water = water.dataOrNull()
    val habits = habits.dataOrNull()
    val logged = if (weights == null || food == null || workouts == null || water == null || habits == null) {
        null
    } else {
        val all = weights.map { it.day } + food.map { it.day } + workouts.map { it.date } +
            water.mlPerDay.filterValues { it > 0 }.keys + habits.flatMap { it.doneDates }
        all.toSet().count { it in dates && it <= today }
    }
    return Overview(
        period = period,
        loggedDays = logged,
        days = dates.days.count { it <= today },
        weightChangeKg = weights?.trend()?.filter { it.day in dates }?.trendChangeKg(),
        workouts = workouts?.count { it.date in dates },
        habits = habits?.map { it.shareIn(dates, today) }
            ?.let { shares -> DayShare(shares.sumOf { it.done }, shares.sumOf { it.planned }) },
    )
}

private fun <T> Load<T>.dataOrNull(): T? = (this as? Load.Ready)?.data

/** Whether anything was done, not only planned. */
internal val SavedDay.isDone: Boolean get() = exercises.any { it.isStarted }

/** Swiping further than this changes the period. */
private val SWIPE = 56.dp

/** The teal card on top. Swiping it goes through time, like the arrows above it. */
@Composable
internal fun OverviewCard(state: ProgressState, units: Units, onPrevious: () -> Unit, onNext: (() -> Unit)?) {
    // While another period loads, the numbers stay and then count to the new ones.
    val last = remember { arrayOfNulls<Overview>(1) }
    val overview = state.overview()?.also { last[0] = it } ?: last[0]
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(heroBrush())
                .pointerInput(Unit) {
                    val far = SWIPE.toPx()
                    var moved = 0f
                    val settle = { scope.launch { offset.animateTo(0f, spring(0.7f, Spring.StiffnessMediumLow)) } }
                    detectHorizontalDragGestures(
                        onDragStart = { moved = 0f },
                        onDragEnd = {
                            if (moved > far) previous() else if (moved < -far) next?.invoke()
                            settle()
                        },
                        onDragCancel = { settle() },
                    ) { change, by ->
                        change.consume()
                        moved += by
                        // Follows the finger only a little, and hardly at all where nothing follows.
                        val follows = if (moved < 0 && next == null) 0.08f else 0.3f
                        scope.launch { offset.snapTo(moved * follows) }
                    }
                }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Large text needs the whole width.
            if (LocalDensity.current.fontScale > 1.2f) {
                LoggedRing(overview, Modifier.align(Alignment.CenterHorizontally))
                Numbers(overview, units, Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    LoggedRing(overview, Modifier)
                    Numbers(overview, units, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LoggedRing(overview: Overview?, modifier: Modifier) {
    val logged = overview?.loggedDays
    val days = overview?.days ?: 0
    val spoken = if (logged == null) "–" else pluralStringResource(R.plurals.progress_logged_spoken, days, logged, days)
    HeroRing(
        if (logged == null || days == 0) 0f else logged / days.toFloat(),
        modifier
            .size(132.dp)
            .clearAndSetSemantics { text = AnnotatedString(spoken) },
    ) {
        // The ring doesn't grow with large text.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.1f))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (logged == null) "–" else countingTo(logged, startsAtZero = true).toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (logged != null) {
                    Text(pluralStringResource(R.plurals.progress_of_days, days, days), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.progress_logged), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Numbers(overview: Overview?, units: Units, modifier: Modifier) = Column(
    modifier
        .clip(CardShape)
        .background(Color.White.copy(alpha = 0.12f))
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    val change = overview?.weightChangeKg?.let { if (units == Units.Metric) it else kgToPounds(it) }
    val weight = change?.let {
        val number = formatNumber(it.absoluteValue)
        // A real minus sign, and none at all for zero.
        val sign = if (number == "0") "" else if (it < 0) "−" else "+"
        "$sign$number ${stringResource(units.weightUnit())}"
    }
    Number(R.drawable.ic_scale, weight, stringResource(R.string.progress_weight_trend))
    val workouts = overview?.workouts
    Number(R.drawable.ic_gym, workouts?.let { countingTo(it, true).toString() }, stringResource(R.string.gym_stat_workouts))
    val habits = overview?.habits?.takeIf { it.planned > 0 }
    Number(
        R.drawable.ic_habit,
        habits?.let { stringResource(R.string.home_done, countingTo(it.done, true), it.planned) },
        stringResource(R.string.progress_habits_done),
    )
}

@Composable
private fun Number(@DrawableRes icon: Int, value: String?, label: String) = Row(
    // Read out as one item.
    Modifier.semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), HeroMint)
    Column {
        Text(value ?: "–", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
