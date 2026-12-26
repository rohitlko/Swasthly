package com.rohitlko.swasthly.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.PartOfDay
import com.rohitlko.swasthly.domain.current
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.theme.DarkHero
import com.rohitlko.swasthly.ui.theme.LightHero
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter


/** Everything about today. The round button with the user's initial opens the profile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    firstName: String?,
    onOpenProfile: () -> Unit,
    cards: List<@Composable () -> Unit>,
    clock: () -> LocalDateTime = LocalDateTime::now,
) {
    // Checked again whenever the app is opened.
    var now by remember { mutableStateOf(clock()) }
    LifecycleResumeEffect(Unit) {
        now = clock()
        onPauseOrDispose { }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = greeting(PartOfDay.at(now.toLocalTime()), firstName),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            // "Good afternoon" is long, also with large text or a long name.
                            autoSize = TextAutoSize.StepBased(14.sp, MaterialTheme.typography.titleLarge.fontSize),
                        )
                        Text(
                            text = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale())),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    val label = stringResource(R.string.home_account)
                    Box(
                        Modifier
                            .padding(end = 8.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenProfile)
                            .padding(2.dp)
                            .clearAndSetSemantics {
                                contentDescription = label
                                role = Role.Button
                                onClick {
                                    onOpenProfile()
                                    true
                                }
                            },
                    ) { Initial(firstName, 44.dp) }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { cards.forEachIndexed { order, card -> Entering(order, card) } }
    }
}

@Composable
private fun greeting(part: PartOfDay, firstName: String?): String {
    val greeting = stringResource(
        when (part) {
            PartOfDay.Morning -> R.string.home_morning
            PartOfDay.Afternoon -> R.string.home_afternoon
            PartOfDay.Evening -> R.string.home_evening
        },
    )
    return if (firstName == null) stringResource(R.string.home_greeting, greeting)
    else stringResource(R.string.home_greeting_name, greeting, firstName)
}

/** The first letter of the user's name, or a person without one. */
@Composable
internal fun Initial(firstName: String?, size: Dp) {
    val letter = firstName?.trim()?.firstOrNull()?.uppercase()
    if (letter == null) {
        RoundIcon(R.drawable.ic_person, size = size)
        return
    }
    val hero = if (isDarkTheme()) DarkHero else LightHero
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(hero.top, hero.bottom))),
        contentAlignment = Alignment.Center,
    ) {
        // Fills its circle the same way, also with large text.
        val fontSize = with(LocalDensity.current) { (size * 0.45f).toSp() }
        Text(letter, color = Color.White, fontSize = fontSize, lineHeight = fontSize * 1.2f, fontWeight = FontWeight.Bold)
    }
}
