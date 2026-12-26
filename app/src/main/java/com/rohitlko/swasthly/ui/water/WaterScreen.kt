package com.rohitlko.swasthly.ui.water

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CalendarButton
import com.rohitlko.swasthly.ui.components.DayHeader
import com.rohitlko.swasthly.ui.components.MonthCalendar
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun WaterScreen(profile: Profile, onBack: () -> Unit, viewModel: WaterViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val month by viewModel.month.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    WaterContent(
        state = state,
        month = month,
        suggestedGoalMl = suggestedWaterGoalMl(profile.weightKg),
        units = profile.units,
        onChoose = viewModel::choose,
        onMoveMonth = viewModel::moveMonth,
        onAdd = viewModel::add,
        onUndo = viewModel::undo,
        onTotalChange = viewModel::setTotal,
        onGoalChange = viewModel::setGoal,
        onBack = onBack,
    )
}

/** One day's water, with a calendar to look back and correct older days. */
@Composable
fun WaterContent(
    state: WaterState,
    month: WaterMonth,
    suggestedGoalMl: Int,
    units: Units,
    onChoose: (LocalDate) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onTotalChange: (Int) -> Unit,
    onGoalChange: (Int?) -> Unit,
    onBack: () -> Unit,
) {
    var isCalendarOpen by rememberSaveable { mutableStateOf(false) }
    // Older goals aren't saved, so every day is compared with the goal of now.
    val goalMl = state.customGoalMl ?: suggestedGoalMl
    AppPage(
        title = stringResource(R.string.water_page_title),
        onBack = onBack,
        actions = { CalendarButton(isCalendarOpen) { isCalendarOpen = it } },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MonthCalendar(
                    isOpen = isCalendarOpen,
                    shown = state.shown,
                    progressOf = { day -> month.totals?.get(day)?.takeIf { it > 0 }?.let { it / goalMl.toFloat() } },
                    describe = { amountText(month.totals?.get(it) ?: 0, units) },
                    onChoose = onChoose,
                    onMoveMonth = onMoveMonth,
                ) { MonthAverage(month, state.shown.month, units) }
                DayHeader(state.shown, onChoose)
                WaterCard(state, suggestedGoalMl, units, onAdd, onUndo, onGoalChange, onTotalChange = onTotalChange)
            }
        }
    }
}

@Composable
private fun MonthAverage(month: WaterMonth, shown: YearMonth, units: Units) {
    val totals = month.totals
    if (totals == null) {
        FormError(R.string.water_error_load.takeIf { !month.isLoading })
        return
    }
    val inMonth = totals.filter { (day, ml) -> ml > 0 && YearMonth.from(day) == shown }.values
    Text(
        text = if (inMonth.isEmpty()) {
            stringResource(R.string.water_month_empty)
        } else {
            val average = amountText(inMonth.average().roundToInt(), units)
            pluralStringResource(R.plurals.water_month_average, inMonth.size, average, inMonth.size)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}
