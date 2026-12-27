package com.rohitlko.swasthly.ui.reminders

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.domain.WATER_HOURS
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.domain.waterTimes
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.RoundIcon
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed
import com.rohitlko.swasthly.ui.food.icon
import com.rohitlko.swasthly.ui.progress.Muted
import com.rohitlko.swasthly.ui.progress.format
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** In the order of the day. */
private val MEALS = listOf(ReminderKind.Breakfast, ReminderKind.Lunch, ReminderKind.Snack, ReminderKind.Dinner)

@Composable
fun RemindersScreen(onBack: () -> Unit, viewModel: RemindersViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(context.canNotify()) }
    // The user may come back from the phone's settings.
    LifecycleResumeEffect(Unit) {
        canNotify = context.canNotify()
        onPauseOrDispose { }
    }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = LocalDateTime.now()
                // Until the next full minute.
                delay(60_000L - now.second * 1_000L)
            }
        }
    }
    val ask = rememberNotificationRequest { canNotify = context.canNotify() }
    RemindersContent(
        settings = settings,
        now = now,
        canNotify = canNotify,
        onChange = { new ->
            if ((new.on - settings.on).isNotEmpty()) ask()
            viewModel.change(new)
        },
        onOpenSettings = context::openNotificationSettings,
        onBack = onBack,
    )
}

@Composable
fun RemindersContent(
    settings: ReminderSettings,
    now: LocalDateTime,
    canNotify: Boolean,
    onChange: (ReminderSettings) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val toggle = { kind: ReminderKind, isOn: Boolean ->
        onChange(settings.copy(on = if (isOn) settings.on + kind else settings.on - kind))
    }
    val setTime = { kind: ReminderKind, time: LocalTime -> onChange(settings.copy(times = settings.times + (kind to time))) }
    val tiles = if (isDarkTheme()) DarkTiles else LightTiles

    @Composable
    fun Single(kind: ReminderKind, @DrawableRes icon: Int, colors: TileColors, @StringRes note: Int) {
        val isOn = kind in settings.on
        TopicCard(icon, kind.title(), colors, isOn, note, onToggle = { toggle(kind, it) }) {
            AnimatedVisibility(isOn) {
                TimeButton(stringResource(kind.title()), settings.timeOf(kind), colors) { setTime(kind, it) }
            }
        }
    }

    AppPage(stringResource(R.string.reminders_title), onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Entering(0) {
                // While they are blocked, a next reminder would be a false promise.
                if (!canNotify && settings.on.isNotEmpty()) Blocked(onOpenSettings)
                else DayCard(settings, now) { toggle(ReminderKind.Weight, true) }
            }
            Entering(1) { Single(ReminderKind.Weight, R.drawable.ic_scale, tiles.weight, R.string.reminder_weight_note) }
            Entering(2) { MealReminders(settings, toggle, setTime) }
            Entering(3) { WaterReminder(settings, tiles.water, onChange, { toggle(ReminderKind.Water, it) }) { setTime(ReminderKind.Water, it) } }
            Entering(4) { Single(ReminderKind.Workout, R.drawable.ic_gym, tiles.workout, R.string.reminder_workout_note) }
            Entering(5) { Single(ReminderKind.Habits, R.drawable.ic_habit, tiles.habits, R.string.reminder_habits_note) }
            Muted(stringResource(R.string.reminders_note), Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun Blocked(onOpenSettings: () -> Unit) = AppCard {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundIcon(R.drawable.ic_habit_alarm)
        Text(stringResource(R.string.reminders_blocked), textAlign = TextAlign.Center)
        Button(onOpenSettings, Modifier.fillMaxWidth()) { Text(stringResource(R.string.reminders_open_settings)) }
    }
}

/** A topic in its colour while it's on, and pale while it's off. Without [onToggle], its rows have the switches. */
@Composable
private fun TopicCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    colors: TileColors,
    isOn: Boolean,
    @StringRes note: Int,
    onToggle: ((Boolean) -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(if (isOn) colors.background else scheme.surfaceContainer, tween(350), label = "background")
    val quiet by animateColorAsState(if (isOn) colors.content else scheme.onSurfaceVariant, tween(350), label = "text")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(28.dp), quiet)
            CardTitle(title, Modifier.weight(1f))
            if (onToggle != null) TopicSwitch(stringResource(title), isOn, colors, onToggle)
        }
        content()
        Text(stringResource(note), style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
}

@Composable
private fun TopicSwitch(name: String, isOn: Boolean, colors: TileColors, onToggle: (Boolean) -> Unit) = Switch(
    isOn, onToggle,
    Modifier.semantics { contentDescription = name },
    colors = SwitchDefaults.colors(checkedTrackColor = colors.content, checkedThumbColor = colors.background),
)

@Composable
private fun MealReminders(
    settings: ReminderSettings,
    onToggle: (ReminderKind, Boolean) -> Unit,
    onTimeChange: (ReminderKind, LocalTime) -> Unit,
) {
    val colors = MaterialTheme.colorScheme.run { TileColors(primaryContainer, onPrimaryContainer) }
    TopicCard(
        R.drawable.ic_lunch, R.string.reminder_meals, colors, MEALS.any { it in settings.on }, R.string.reminder_meals_note,
        onToggle = null,
    ) {
        MEALS.forEach { kind ->
            val isOn = kind in settings.on
            val name = stringResource(kind.title())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(kind.meal!!.icon()), contentDescription = null, Modifier.size(20.dp))
                // With large text, the time moves below the name.
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, Modifier.padding(end = 8.dp), fontWeight = FontWeight.Medium)
                    AnimatedVisibility(isOn) {
                        TimeButton(name, settings.timeOf(kind), colors, isSmall = true) { onTimeChange(kind, it) }
                    }
                }
                TopicSwitch(name, isOn, colors) { onToggle(kind, it) }
            }
        }
    }
}

@Composable
private fun WaterReminder(
    settings: ReminderSettings,
    colors: TileColors,
    onChange: (ReminderSettings) -> Unit,
    onToggle: (Boolean) -> Unit,
    onStartChange: (LocalTime) -> Unit,
) {
    val isOn = ReminderKind.Water in settings.on
    TopicCard(R.drawable.ic_habit_water, R.string.reminder_water, colors, isOn, R.string.reminder_water_note, onToggle) {
        AnimatedVisibility(isOn) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Labelled(R.string.reminder_water_from, colors, settings.timeOf(ReminderKind.Water), onStartChange)
                    Labelled(R.string.reminder_water_until, colors, settings.waterUntil) { onChange(settings.copy(waterUntil = it)) }
                }
                SingleChoiceSegmentedButtonRow(
                    Modifier
                        .fillMaxWidth()
                        // With large text, one name may need two lines. The others then grow with it.
                        .height(IntrinsicSize.Min),
                ) {
                    WATER_HOURS.forEachIndexed { index, hours ->
                        SegmentedButton(
                            selected = hours == settings.waterEveryHours,
                            onClick = { onChange(settings.copy(waterEveryHours = hours)) },
                            shape = SegmentedButtonDefaults.itemShape(index, WATER_HOURS.size),
                            modifier = Modifier.fillMaxHeight(),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = colors.content, activeContentColor = colors.background,
                                inactiveContainerColor = Color.Transparent,
                            ),
                            icon = {},
                        ) {
                            Text(pluralStringResource(R.plurals.reminder_every_hours, hours, hours), textAlign = TextAlign.Center)
                        }
                    }
                }
                val times = settings.waterTimes().map { timeText(it) }
                val spoken = stringResource(R.string.reminder_water_times, times.joinToString())
                FlowRow(
                    Modifier
                        .animateContentSize()
                        .clearAndSetSemantics { contentDescription = spoken },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    times.forEach {
                        Text(
                            it,
                            Modifier
                                .clip(CircleShape)
                                .background(colors.content.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Labelled(@StringRes label: Int, colors: TileColors, time: LocalTime, onChange: (LocalTime) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = colors.content)
        TimeButton(stringResource(label), time, colors, onChange = onChange)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(
    name: String,
    time: LocalTime,
    colors: TileColors,
    isSmall: Boolean = false,
    onChange: (LocalTime) -> Unit,
) {
    var showsPicker by remember { mutableStateOf(false) }
    val shown = timeText(time)
    val description = stringResource(R.string.reminder_change_time, name, shown)
    val touches = remember { MutableInteractionSource() }
    Box(
        Modifier
            .shrinkWhenPressed(touches)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.content.copy(alpha = 0.12f))
            .clickable(touches, ripple(), role = Role.Button) { showsPicker = true }
            .heightIn(min = 48.dp)
            .padding(horizontal = if (isSmall) 14.dp else 18.dp, vertical = 6.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            shown,
            Modifier.clearAndSetSemantics { },
            style = MaterialTheme.typography.run { if (isSmall) titleMedium else headlineMedium },
            fontWeight = FontWeight.Bold,
        )
    }
    if (!showsPicker) return
    val picker = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = { showsPicker = false },
        title = { Text(name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TimePicker(
                    picker,
                    colors = TimePickerDefaults.colors(
                        periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        periodSelectorSelectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onChange(LocalTime.of(picker.hour, picker.minute))
                    showsPicker = false
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton({ showsPicker = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Follows the phone's 12 or 24 hour setting. */
@Composable
internal fun timeText(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm\u00A0a"
    return time.format(DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0]))
}

@StringRes
internal fun ReminderKind.title(): Int = when (this) {
    ReminderKind.Weight -> R.string.reminder_weight
    ReminderKind.Breakfast -> R.string.meal_breakfast
    ReminderKind.Lunch -> R.string.meal_lunch
    ReminderKind.Dinner -> R.string.meal_dinner
    ReminderKind.Snack -> R.string.meal_snack
    ReminderKind.Water -> R.string.reminder_water
    ReminderKind.Workout -> R.string.reminder_workout
    ReminderKind.Habits -> R.string.reminder_habits
}
