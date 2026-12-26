package com.rohitlko.swasthly.ui.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.gym.locale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun ProgressScreen(
    profile: Profile,
    onOpenCalendar: () -> Unit,
    onBack: () -> Unit,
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
        onOpenCalendar = onOpenCalendar,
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
    onOpenCalendar: () -> Unit,
    onBack: () -> Unit,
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
            RangePicker(period.range, onRange)
            PeriodHeader(
                title = periodTitle(period),
                onPrevious = onPrevious,
                onNext = onNext.takeIf { period.back > 0 },
                onToday = onToday.takeIf { period.back > 0 },
            )
            LoadCard(R.string.progress_weight, state.weights) { WeightProgress(it, period, profile, onOpenCalendar) }
            LoadCard(R.string.progress_calories, state.food) {
                CaloriesProgress(it, period, calculateCaloriePlan(profile, period.today).target)
            }
            LoadCard(R.string.progress_macros, state.food) { MacrosProgress(it, period) }
            LoadCard(R.string.progress_workouts, state.workouts) { WorkoutsProgress(it, period) }
            LoadCard(R.string.progress_water, state.water) {
                WaterProgress(it, period, it.customGoalMl ?: suggestedWaterGoalMl(profile.weightKg), profile.units)
            }
            LoadCard(R.string.progress_habits, state.habits) { HabitsProgress(it, period) }
            Muted(stringResource(R.string.progress_note))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangePicker(range: ProgressRange, onChange: (ProgressRange) -> Unit) {
    // With large text, one name may need two lines. The others then grow with it.
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        ProgressRange.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == range,
                onClick = { onChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, ProgressRange.entries.size),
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

@Composable
private fun <T> LoadCard(@StringRes title: Int, load: Load<T>, content: @Composable ColumnScope.(T) -> Unit) = AppCard {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CardTitle(title)
        when (load) {
            Load.Loading -> Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            Load.Failed -> FormError(R.string.progress_error_load)
            is Load.Ready -> content(load.data)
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
