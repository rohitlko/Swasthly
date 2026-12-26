package com.rohitlko.swasthly.ui.weight

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.PeriodHeader
import com.rohitlko.swasthly.ui.gym.WeekdayLetters
import com.rohitlko.swasthly.ui.gym.locale
import com.rohitlko.swasthly.ui.gym.weightUnit
import com.rohitlko.swasthly.ui.profile.showWeight
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun WeightCalendarScreen(
    profile: Profile,
    onOpenReminders: () -> Unit,
    onEditProfile: () -> Unit,
    onBack: () -> Unit,
    viewModel: WeightCalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    WeightCalendarContent(
        state = state,
        profile = profile,
        onMove = viewModel::moveMonth,
        onToday = viewModel::goToToday,
        onSave = { day, kg -> viewModel.save(day, kg, profile) },
        onRemove = viewModel::remove,
        onBack = onBack,
        today = { WeightSection(profile, onOpenReminders, onEditProfile) },
    )
}

/** Each day of a month with its weight. Tapping a day adds or corrects it. */
@Composable
fun WeightCalendarContent(
    state: WeightCalendarState,
    profile: Profile,
    onMove: (Long) -> Unit,
    onToday: () -> Unit,
    onSave: (LocalDate, Double) -> Unit,
    onRemove: (LocalDate) -> Unit,
    onBack: () -> Unit,
    today: @Composable () -> Unit = {},
) {
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val units = profile.units
    val isCurrent = state.month == YearMonth.from(state.today)
    AppPage(stringResource(R.string.weight_calendar_title), onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            today()
            PeriodHeader(
                title = state.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale())),
                onPrevious = { onMove(-1) },
                onNext = { onMove(1) }.takeIf { !isCurrent },
                onToday = onToday.takeIf { !isCurrent },
            )
            FormError(state.error)
            val weights = state.weights
            if (weights == null) {
                if (state.isLoading) {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
                } else {
                    FormError(R.string.weight_error_load)
                }
                return@Column
            }
            AppCard {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WeekdayLetters()
                    calendarOf(state.month).chunked(7).forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { day ->
                                Day(
                                    day = day,
                                    weight = weights[day]?.let { showWeight(it, units) },
                                    unit = stringResource(units.weightUnit()),
                                    isToday = day == state.today,
                                    onClick = { editing = day }.takeIf { day <= state.today },
                                    modifier = Modifier
                                        .weight(1f)
                                        .alpha(if (YearMonth.from(day) == state.month) 1f else 0.4f),
                                )
                            }
                        }
                    }
                }
            }
            val inMonth = weights.filterKeys { YearMonth.from(it) == state.month }.values
            Text(
                if (inMonth.isEmpty()) {
                    stringResource(R.string.weight_calendar_empty)
                } else {
                    val average = "${showWeight(inMonth.average(), units)} ${stringResource(units.weightUnit())}"
                    pluralStringResource(R.plurals.weight_calendar_average, inMonth.size, average, inMonth.size)
                },
            )
            Text(
                stringResource(R.string.weight_calendar_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    editing?.let { day ->
        val weights = state.weights.orEmpty()
        // The closest earlier weight is the best guess.
        val before = weights.keys.filter { it <= day }.maxOrNull()
        WeightDialog(
            title = if (day == state.today) stringResource(R.string.weight_dialog_title)
            else stringResource(R.string.weight_dialog_day, dayText(day)),
            startKg = weights[before] ?: profile.weightKg,
            units = units,
            onSave = { onSave(day, it) },
            onRemove = { onRemove(day) }.takeIf { day in weights },
            onClose = { editing = null },
        )
    }
}

@Composable
private fun Day(
    day: LocalDate,
    weight: String?,
    unit: String,
    isToday: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val date = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale()))
    val description = if (weight == null) stringResource(R.string.weight_day_empty, date)
    else stringResource(R.string.weight_day, date, "$weight $unit")
    Box(
        modifier = modifier
            .aspectRatio(0.85f)
            .clip(shape)
            .background(if (weight != null) scheme.secondaryContainer else Color.Transparent)
            .then(if (isToday) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isToday) scheme.primary else scheme.onSurfaceVariant,
            )
            // Keeps its place, so all dates line up.
            Text(
                weight.orEmpty(),
                color = scheme.onSecondaryContainer,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp),
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}
