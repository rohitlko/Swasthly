package com.rohitlko.swasthly.ui.weight

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.WayToGoal
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.profile.showWeight
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.HeroMint
import java.time.format.DateTimeFormatter

/** From the first weigh-in to the target weight, on the teal cards. */
@Composable
internal fun WayToTarget(way: WayToGoal, units: Units, showsNow: Boolean = true) {
    @Composable
    fun text(kg: Double) = weightText(showWeight(kg, units), units)
    val isReached = way.leftKg == 0.0
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (isReached) stringResource(R.string.home_target_reached) else stringResource(R.string.profile_to_go, text(way.leftKg)),
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (showsNow) Text(stringResource(R.string.profile_weight_now, text(way.nowKg)), style = MaterialTheme.typography.labelLarge)
    }
    WayBar(way.progress)
    Row {
        End(R.string.profile_start, text(way.startKg), Alignment.Start)
        End(R.string.profile_fact_target, text(way.targetKg), Alignment.End)
    }
    way.reachedOn?.let { date ->
        val month = date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale()))
        Text(stringResource(R.string.profile_reached_around, month), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RowScope.End(@StringRes name: Int, value: String, side: Alignment.Horizontal) = Column(
    Modifier
        .weight(1f)
        // Read out as one item.
        .semantics(mergeDescendants = true) {},
    horizontalAlignment = side,
) {
    Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text(stringResource(name), style = MaterialTheme.typography.labelMedium)
}

/** Only a picture: the numbers are written around it. */
@Composable
private fun WayBar(progress: Float) {
    val length = remember { Animatable(0f) }
    LaunchedEffect(progress) { length.animateTo(progress, tween(1_100, easing = FastOutSlowInEasing)) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val line = 10.dp.toPx()
        val radius = size.height / 2
        val end = Offset(radius + (size.width - 2 * radius) * length.value, center.y)
        drawLine(Color.White.copy(alpha = 0.22f), Offset(radius, center.y), Offset(size.width - radius, center.y), line, StrokeCap.Round)
        drawLine(
            Brush.horizontalGradient(listOf(HeroMint, Color.White), 0f, end.x.coerceAtLeast(1f)),
            Offset(radius, center.y), end, line, StrokeCap.Round,
        )
        // Where the user is now.
        drawCircle(Color.White, radius, end)
    }
}
