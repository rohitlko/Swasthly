package com.rohitlko.swasthly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.ui.theme.DarkHero
import com.rohitlko.swasthly.ui.theme.HeroMint
import com.rohitlko.swasthly.ui.theme.LightHero
import com.rohitlko.swasthly.ui.theme.isDarkTheme


/** The teal gradient of the big cards on Home and Gym. The text on it is white. */
@Composable
internal fun heroBrush(): Brush {
    val hero = if (isDarkTheme()) DarkHero else LightHero
    return Brush.linearGradient(listOf(hero.top, hero.bottom))
}

/** A white ring for the gradient, which fills up when the page opens. */
@Composable
internal fun HeroRing(progress: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val filled = remember { Animatable(0f) }
    LaunchedEffect(progress) { filled.animateTo(progress, tween(1_100, easing = FastOutSlowInEasing)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val line = 14.dp.toPx()
            val corner = Offset(line / 2, line / 2)
            val area = Size(size.width - line, size.height - line)
            drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, corner, area, style = Stroke(line))
            // A round end would show a dot even when nothing was done.
            if (filled.value > 0) {
                drawArc(
                    Brush.verticalGradient(listOf(Color.White, HeroMint)), -90f, 360 * filled.value, false, corner, area,
                    style = Stroke(line, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}
