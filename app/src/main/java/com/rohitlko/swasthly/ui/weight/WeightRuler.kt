package com.rohitlko.swasthly.ui.weight

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.profile.formatNumber
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private val TENTH_WIDTH = 10.dp

/** How far a quick swipe keeps rolling, in seconds of its speed. */
private const val ROLL_SECONDS = 0.18f

/** A ruler to pull under a fixed line. It ticks softly at every tenth, and rolls on after a quick swipe. */
@Composable
internal fun WeightRuler(tenths: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    val position = remember { Animatable(tenths.coerceIn(range).toFloat()) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val tenthWidth = with(LocalDensity.current) { TENTH_WIDTH.toPx() }
    val change by rememberUpdatedState(onChange)
    var isPulled by remember { mutableStateOf(false) }
    // Follows − and + and the keyboard, but never fights the finger.
    LaunchedEffect(tenths) {
        val wanted = tenths.coerceIn(range)
        if (!isPulled && wanted != position.value.roundToInt()) position.animateTo(wanted.toFloat(), tween(250))
    }
    LaunchedEffect(isPulled) {
        if (!isPulled) return@LaunchedEffect
        snapshotFlow { position.value.roundToInt() }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            change(it)
        }
    }
    val pull = rememberDraggableState { moved ->
        scope.launch {
            position.snapTo((position.value - moved / tenthWidth).coerceIn(range.first.toFloat(), range.last.toFloat()))
        }
    }
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(color = scheme.onSurfaceVariant)
    val name = stringResource(R.string.weight_ruler)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(CardShape)
            .background(scheme.surfaceContainerHighest)
            .semantics {
                contentDescription = name
                stateDescription = "${formatNumber(tenths / 10.0)} $unit"
                progressBarRangeInfo = ProgressBarRangeInfo(tenths.toFloat(), range.first.toFloat()..range.last.toFloat())
                setProgress { wanted ->
                    change(wanted.roundToInt().coerceIn(range))
                    true
                }
            }
            .draggable(
                pull, Orientation.Horizontal,
                onDragStarted = { isPulled = true },
                onDragStopped = { speed ->
                    val end = (position.value - speed * ROLL_SECONDS / tenthWidth).roundToInt().coerceIn(range)
                    position.animateTo(end.toFloat(), spring(stiffness = Spring.StiffnessLow))
                    change(end)
                    isPulled = false
                },
            ),
    ) {
        val visible = (size.width / 2 / tenthWidth).toInt() + 10
        val now = position.value
        for (mark in (now.toInt() - visible).coerceAtLeast(range.first)..(now.toInt() + visible).coerceAtMost(range.last)) {
            val x = center.x + (mark - now) * tenthWidth
            // Fades out towards both sides.
            val strength = (1 - ((x - center.x) / center.x).absoluteValue).coerceIn(0f, 1f)
            val height = if (mark % 10 == 0) 34.dp else if (mark % 5 == 0) 24.dp else 15.dp
            drawLine(
                scheme.onSurfaceVariant.copy(alpha = strength * if (mark % 5 == 0) 0.9f else 0.5f),
                Offset(x, 0f), Offset(x, height.toPx()), 2.dp.toPx(), StrokeCap.Round,
            )
            if (mark % 10 == 0) {
                val text = measurer.measure((mark / 10).toString(), style)
                drawText(text, topLeft = Offset(x - text.size.width / 2f, 42.dp.toPx()), alpha = strength)
            }
        }
        drawLine(scheme.primary, Offset(center.x, 0f), Offset(center.x, 42.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
    }
}
