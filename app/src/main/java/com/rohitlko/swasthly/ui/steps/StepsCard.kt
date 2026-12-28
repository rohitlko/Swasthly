package com.rohitlko.swasthly.ui.steps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.Tag
import com.rohitlko.swasthly.ui.components.countingTo
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme

/** Steps on Home, above the tiles. Without Health Connect, or after "Not now", there is nothing at all. */
@Composable
fun StepsSection(onOpen: () -> Unit, viewModel: StepsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepStepsFresh(viewModel)
    val links = stepsLinks(viewModel)
    AnimatedVisibility(state.isOnHome) {
        // The space below belongs to the card, so nothing is left when it goes.
        Box(Modifier.padding(bottom = 16.dp)) { StepsCard(state, links, onOpen, viewModel::hide) }
    }
}

@Composable
fun StepsCard(state: StepsState, links: StepsLinks, onOpen: () -> Unit, onNotNow: () -> Unit) {
    if (state.access != StepsAccess.Connected) return ConnectSteps(state, links, onNotNow)
    val colors = (if (isDarkTheme()) DarkTiles else LightTiles).steps
    val touches = remember { MutableInteractionSource() }
    val steps = state.stepsToday
    Row(
        Modifier
            .fillMaxWidth()
            .shrinkWhenPressed(touches)
            .clip(CardShape)
            .background(colors.background)
            .clickable(touches, ripple(), role = Role.Button, onClick = onOpen)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepsRing((steps ?: 0) / state.goal.toFloat(), colors)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.steps_title), style = MaterialTheme.typography.labelMedium, color = colors.content)
            // With large text, the tag moves below the number.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    // A dash rather than a zero: maybe nothing is counting.
                    if (steps == null) "–" else stepsNumber(countingTo(steps, startsAtZero = true)),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (steps != null && steps >= state.goal) Tag(stringResource(R.string.water_reached_day), isAccent = true)
            }
            val detail = when {
                state.hasFailed -> stringResource(R.string.steps_error_short)
                steps == null && !state.isLoading -> stringResource(R.string.steps_none_today)
                else -> stringResource(R.string.steps_of_goal, state.goal)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colors.content)
    }
}

@Composable
private fun StepsRing(progress: Float, colors: TileColors) {
    val filled = remember { Animatable(0f) }
    LaunchedEffect(progress) { filled.animateTo(progress.coerceIn(0f, 1f), tween(1_000, easing = FastOutSlowInEasing)) }
    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val line = 6.dp.toPx()
            val area = Size(size.width - line, size.height - line)
            val corner = Offset(line / 2, line / 2)
            drawArc(colors.content.copy(alpha = 0.18f), 0f, 360f, false, corner, area, style = Stroke(line))
            if (filled.value > 0) {
                drawArc(colors.content, -90f, 360 * filled.value, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
            }
        }
        Icon(painterResource(R.drawable.ic_habit_walk), contentDescription = null, Modifier.size(26.dp), colors.content)
    }
}
