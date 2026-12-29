package com.rohitlko.swasthly.ui.progress

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** The pages that the cards open. */
class ProgressLinks(
    val onWeight: () -> Unit,
    val onFood: () -> Unit,
    val onGym: () -> Unit,
    val onWater: () -> Unit,
    val onHabits: () -> Unit,
    val onSteps: () -> Unit,
)

@Composable
fun ProgressScreen(
    profile: Profile,
    links: ProgressLinks,
    onBack: (() -> Unit)?,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    ProgressContent(
        state = state,
        profile = profile,
        onRange = viewModel::setRange,
        onPrevious = viewModel::goBack,
        onNext = viewModel::goForward,
        onToday = viewModel::goToToday,
        links = links,
        onBack = onBack,
    )
}

@Composable
fun ProgressContent(
    state: ProgressState,
    profile: Profile,
    onRange: (ProgressRange) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    links: ProgressLinks,
    onBack: (() -> Unit)?,
) {
    val period = state.period
    AppPage(stringResource(R.string.progress_title), onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RangePicker(period.range, onChange = onRange)
            PeriodHeader(
                title = periodTitle(period),
                onPrevious = onPrevious,
                onNext = onNext.takeIf { period.back > 0 },
                onToday = onToday.takeIf { period.back > 0 },
            )
            Entering(0) {
                OverviewCard(state, profile.units, onPrevious, onNext.takeIf { period.back > 0 })
            }
            val tiles = if (isDarkTheme()) DarkTiles else LightTiles
            val teal = MaterialTheme.colorScheme.run { TileColors(secondaryContainer, primary) }
            Entering(1) {
                TopicCard(R.string.progress_weight, R.drawable.ic_scale, tiles.weight, links.onWeight, state.weights, period) { data, shown ->
                    WeightProgress(data, shown, profile, links.onWeight)
                }
            }
            state.steps?.let { steps ->
                Entering(2) {
                    TopicCard(R.string.steps_title, R.drawable.ic_habit_walk, tiles.steps, links.onSteps, steps, period) { data, shown ->
                        StepsProgress(data, shown)
                    }
                }
            }
            Entering(3) {
                TopicCard(R.string.progress_calories, R.drawable.ic_lunch, teal, links.onFood, state.food, period) { data, shown ->
                    CaloriesProgress(data, shown, calculateCaloriePlan(profile, shown.today).target)
                }
            }
            Entering(4) {
                TopicCard(R.string.progress_macros, R.drawable.ic_chart, teal, links.onFood, state.food, period) { data, shown ->
                    MacrosProgress(data, shown)
                }
            }
            Entering(5) {
                TopicCard(R.string.progress_workouts, R.drawable.ic_gym, tiles.workout, links.onGym, state.workouts, period) { data, shown ->
                    WorkoutsProgress(data, shown, profile.units)
                }
            }
            Entering(6) {
                TopicCard(R.string.progress_water, R.drawable.ic_habit_water, tiles.water, links.onWater, state.water, period) { data, shown ->
                    WaterProgress(data, shown, data.customGoalMl ?: suggestedWaterGoalMl(profile.weightKg), profile.units)
                }
            }
            Entering(7) {
                TopicCard(R.string.progress_habits, R.drawable.ic_habit, tiles.habits, links.onHabits, state.habits, period) { data, shown ->
                    HabitsProgress(data, shown)
                }
            }
            Muted(stringResource(R.string.progress_note))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RangePicker(
    range: ProgressRange,
    options: List<ProgressRange> = ProgressRange.entries,
    onChange: (ProgressRange) -> Unit,
) {
    // With large text, one name may need two lines. The others then grow with it.
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == range,
                onClick = { onChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.fillMaxHeight(),
                icon = {},
            ) {
                Text(
                    stringResource(
                        when (option) {
                            ProgressRange.Week -> R.string.gym_week
                            ProgressRange.Month -> R.string.gym_month
                            ProgressRange.ThreeMonths -> R.string.progress_three_months
                        },
                    ),
                )
            }
        }
    }
}

/** One topic in its own colour. The title opens its page. */
@Composable
private fun <T> TopicCard(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    colors: TileColors,
    onOpen: () -> Unit,
    load: Load<T>,
    period: ProgressPeriod,
    content: @Composable ColumnScope.(T, ProgressPeriod) -> Unit,
) = AppCard {
    // While another period loads, the old one stays, so the charts can glide to the new values.
    val last = remember { arrayOfNulls<Pair<T, ProgressPeriod>>(1) }
    when (load) {
        Load.Loading -> Unit
        Load.Failed -> last[0] = null
        is Load.Ready -> last[0] = load.data to period
    }
    val shown = last[0]
    val alpha by animateFloatAsState(
        targetValue = if (load == Load.Loading) 0.4f else 1f,
        animationSpec = tween(200, delayMillis = if (load == Load.Loading) 250 else 0),
        label = "loading",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), colors.content) }
        CardTitle(title, Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(
        scheme.copy(
            primary = colors.content,
            primaryContainer = colors.background,
            onPrimaryContainer = colors.content,
            secondaryContainer = colors.background,
            onSecondaryContainer = colors.content,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (shown == null) 1f else alpha)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                shown != null -> content(shown.first, shown.second)
                load == Load.Failed -> FormError(R.string.progress_error_load)
                else -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        }
    }
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
)

@Composable
private fun periodTitle(period: ProgressPeriod): String {
    val dates = period.dates
    return when (period.range) {
        ProgressRange.Week -> datesText(dates)
        ProgressRange.Month -> dates.from.format("LLLL yyyy")
        ProgressRange.ThreeMonths -> "${dates.from.format("LLL")} – ${dates.to.format("LLL yyyy")}"
    }
}

/** "Wed, 23 Dec", or "21 Dec – 27 Dec" for a week. */
@Composable
internal fun datesText(dates: Dates): String =
    if (dates.from == dates.to) dates.from.format("EEE, d MMM")
    else "${dates.from.format("d MMM")} – ${dates.to.format("d MMM")}"

@Composable
internal fun LocalDate.format(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, locale()))

/** Just enough labels to find a date. Null for the slots in between. */
@Composable
internal fun slotLabels(slots: List<Dates>, range: ProgressRange): List<String?> {
    val locale = locale()
    fun LocalDate.month() = month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    val isDaily = slots.all { it.from == it.to }
    return slots.mapIndexed { index, slot ->
        val day = slot.from
        when {
            range == ProgressRange.ThreeMonths ->
                day.month().takeIf { index == 0 || slots[index - 1].from.month != day.month }
            range == ProgressRange.Week -> day.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            isDaily -> day.dayOfMonth.toString().takeIf { day.dayOfMonth % 7 == 1 }
            else -> "${day.dayOfMonth} ${day.month()}"
        }
    }
}
