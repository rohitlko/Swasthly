package com.rohitlko.swasthly.ui.auth

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.heroBrush
import com.rohitlko.swasthly.ui.components.isTyping
import com.rohitlko.swasthly.ui.theme.HeroMint
import com.rohitlko.swasthly.ui.theme.isDarkTheme

/** On a screen this low, for example when the phone is turned, the form needs all the room. */
private val LOW_SCREEN = 500.dp

/** Shared layout for the pages before the app opens: the logo on teal, and the form on a sheet below. */
@Composable
fun AuthFormLayout(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    WhiteStatusIcons()
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val isSmall = isTyping() || height < LOW_SCREEN
    Column(
        Modifier
            .fillMaxSize()
            .background(heroBrush()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header(isSmall)
        Sheet(Modifier.weight(1f)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .semantics { heading() },
            )
            content()
        }
    }
}

/** Makes room while someone types. */
@Composable
private fun Header(isSmall: Boolean) {
    val logoSize by animateDpAsState(if (isSmall) 40.dp else 88.dp, tween(300), label = "logo")
    Column(
        Modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = if (isSmall) 8.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(Modifier.size(logoSize))
        AnimatedVisibility(!isSmall) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.app_name),
                    Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(stringResource(R.string.auth_line), color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Sheet(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    // Rises once, not again when coming back to the page.
    var hasRisen by rememberSaveable { mutableStateOf(false) }
    val risen = remember { Animatable(if (hasRisen) 1f else 0f) }
    LaunchedEffect(Unit) {
        hasRisen = true
        risen.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    Surface(
        modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = (1 - risen.value) * 80.dp.toPx() },
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

/** The heart in the ring, for the gradient. The ring draws itself when the page opens. */
@Composable
private fun Logo(modifier: Modifier) {
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(1_100, delayMillis = 150, easing = FastOutSlowInEasing)) }
    // The same shape as in ic_logo, around the middle of the ring.
    val heart = remember {
        Path().apply {
            moveTo(0f, 17f)
            cubicTo(-16f, 6f, -17f, -4f, -13.5f, -8.5f)
            cubicTo(-9.5f, -13.5f, -3f, -12.5f, 0f, -6.5f)
            cubicTo(3f, -12.5f, 9.5f, -13.5f, 13.5f, -8.5f)
            cubicTo(17f, -4f, 16f, 6f, 0f, 17f)
            close()
        }
    }
    Canvas(modifier) {
        // The ring is 27 wide from its middle, and its line 7.
        val unit = size.minDimension / 61
        val line = 7 * unit
        val corner = Offset(line / 2, line / 2)
        val area = Size(size.width - line, size.height - line)
        drawArc(Color.White.copy(alpha = 0.22f), 0f, 360f, false, corner, area, style = Stroke(line))
        drawArc(HeroMint, -90f, 259f * drawn.value, false, corner, area, style = Stroke(line, cap = StrokeCap.Round))
        withTransform({
            translate(center.x, center.y)
            scale(unit * (0.8f + 0.2f * drawn.value), unit * (0.8f + 0.2f * drawn.value), Offset.Zero)
        }) { drawPath(heart, Color.White) }
    }
}

/** How many of these pages are on the screen. While one slides away, the next is already there. */
private var tealTops = 0

/** The clock and the battery stand on teal here, also in the light look. */
@Composable
private fun WhiteStatusIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val isDark = isDarkTheme()
    val latestIsDark by rememberUpdatedState(isDark)
    // After MainActivity has set them for the chosen appearance.
    LaunchedEffect(window, isDark) { WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false }
    DisposableEffect(window) {
        tealTops++
        onDispose {
            tealTops--
            if (tealTops == 0) WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !latestIsDark
        }
    }
}
