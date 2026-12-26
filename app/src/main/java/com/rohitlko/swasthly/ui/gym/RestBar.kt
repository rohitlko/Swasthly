package com.rohitlko.swasthly.ui.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.reminders.AskOnceForRestAlert
import com.rohitlko.swasthly.ui.theme.LightHero
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 200L

/** Counts down the rest. The screen stays on meanwhile. */
@Composable
internal fun RestBar(rest: Rest?, onAdd: (seconds: Int) -> Unit, onSkip: () -> Unit, onOver: () -> Unit) {
    if (rest == null) return
    AskOnceForRestAlert()
    var left by remember(rest) { mutableLongStateOf(rest.endsAtMillis - System.currentTimeMillis()) }
    LaunchedEffect(rest) {
        while (left > 0) {
            delay(TICK_MILLIS)
            left = rest.endsAtMillis - System.currentTimeMillis()
        }
        onOver()
    }
    val seconds = ((left + 999) / 1000).coerceAtLeast(0).toInt()
    val text = "%d:%02d".format(locale(), seconds / 60, seconds % 60)
    // Small enough steps to look smooth without an animation.
    val part = (left / (rest.seconds * 1000f)).coerceIn(0f, 1f)
    val spoken = stringResource(R.string.gym_rest_left, text)
    Surface(
        Modifier.keepScreenOn(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = Color.Transparent,
        contentColor = Color.White,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .background(heroBrush())
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(104.dp)
                    .clearAndSetSemantics { contentDescription = spoken }
                    .drawBehind {
                        val line = 9.dp.toPx()
                        val corner = Offset(line / 2, line / 2)
                        val area = Size(size.width - line, size.height - line)
                        drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, corner, area, style = Stroke(line))
                        if (part > 0) {
                            drawArc(Color.White, -90f, 360 * part, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // The ring doesn't grow with large text.
                val fontSize = with(LocalDensity.current) { 27.dp.toSp() }
                Text(text, fontSize = fontSize, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.gym_resting),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        { onAdd(15) },
                        colors = ButtonDefaults.filledTonalButtonColors(Color.White.copy(alpha = 0.18f), Color.White),
                    ) { Text(stringResource(R.string.gym_rest_more)) }
                    Button(onSkip, colors = ButtonDefaults.buttonColors(Color.White, LightHero.bottom)) { Text(stringResource(R.string.gym_rest_skip)) }
                }
            }
        }
    }
}
