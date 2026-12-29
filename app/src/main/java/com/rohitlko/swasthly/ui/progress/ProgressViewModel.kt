package com.rohitlko.swasthly.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.habits.HabitsRepository
import com.rohitlko.swasthly.data.steps.StepsAvailability
import com.rohitlko.swasthly.data.steps.StepsSource
import com.rohitlko.swasthly.data.steps.StepsStore
import com.rohitlko.swasthly.data.water.WaterRepository
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.Dates
import com.rohitlko.swasthly.domain.ProgressRange
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.firstStepsDay
import com.rohitlko.swasthly.domain.isCountedBefore
import com.rohitlko.swasthly.domain.periodBefore
import com.rohitlko.swasthly.domain.periodOf
import com.rohitlko.swasthly.domain.stepsToRead
import com.rohitlko.swasthly.domain.withTrendDays
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Each card loads by itself, so one problem doesn't hide the others. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data object Failed : Load<Nothing>
    data class Ready<T>(val data: T) : Load<T>
}

data class ProgressPeriod(val today: LocalDate, val range: ProgressRange = ProgressRange.Week, val back: Int = 0) {
    val dates: Dates get() = periodOf(range, today, back)
    val before: Dates? get() = periodBefore(range, today, back)
}

/** Without a [customGoalMl], the suggested goal counts. */
data class WaterRecord(val mlPerDay: Map<LocalDate, Int>, val customGoalMl: Int?)

/** @param perDay also a few days before the period and the one before it, see [isCountedBefore] */
data class StepsHistory(val perDay: Map<LocalDate, Int>, val goal: Int, val firstDay: LocalDate)

/** Everything except habits also includes the period before, and weights a few days more for the trend. */
data class ProgressState(
    val period: ProgressPeriod,
    val weights: Load<List<WeightEntry>> = Load.Loading,
    val food: Load<List<FoodEntry>> = Load.Loading,
    val workouts: Load<List<SavedDay>> = Load.Loading,
    val water: Load<WaterRecord> = Load.Loading,
    val habits: Load<List<Habit>> = Load.Loading,
    /** Null while steps aren't connected: then there is no card. */
    val steps: Load<StepsHistory>? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val weightRepository: WeightRepository,
    private val foodLogRepository: FoodLogRepository,
    private val gymRepository: GymRepository,
    private val waterRepository: WaterRepository,
    private val habitsRepository: HabitsRepository,
    private val stepsSource: StepsSource,
    private val stepsStore: StepsStore,
    private val clock: Clock,
) : ViewModel() {

    private val period = MutableStateFlow(ProgressPeriod(LocalDate.now(clock)))

    /** Steps don't tell when there are new ones, so they are read again each time the page opens. */
    private val timesOpened = MutableStateFlow(0)

    val state: StateFlow<ProgressState> =
        combine(authRepository.user.map { it?.id }, period, ::Pair)
            .distinctUntilChanged()
            .flatMapLatest { (userId, period) ->
                if (userId == null) flowOf(ProgressState(period)) else load(userId, period)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState(period.value))

    private fun load(userId: String, period: ProgressPeriod): Flow<ProgressState> {
        val dates = period.dates.let { Dates(period.before?.from ?: it.from, it.to) }
        val trendDates = dates.withTrendDays()
        val water = combine(
            waterRepository.observeTotals(userId, dates.from, dates.to),
            waterRepository.observeGoal(userId),
        ) { totals, goal -> totals?.let { WaterRecord(it, goal) } }
        return combine(
            weightRepository.observeDays(userId, trendDates.from, trendDates.to).asLoad(),
            foodLogRepository.observeDays(userId, dates.from, dates.to).asLoad(),
            gymRepository.observeDays(userId, dates.from, dates.to).asLoad(),
            water.asLoad(),
            habitsRepository.observe(userId).asLoad(),
        ) { weights, food, workouts, waterRecord, habits ->
            ProgressState(period, weights, food, workouts, waterRecord, habits)
        }.combine(steps(userId, period)) { state, steps -> state.copy(steps = steps) }
    }

    private fun steps(userId: String, period: ProgressPeriod): Flow<Load<StepsHistory>?> = flow {
        var isFirst = true
        timesOpened.collect {
            val settings = stepsStore.load(userId)
            val connectedOn = settings.connectedOn
            if (connectedOn == null || stepsSource.availability != StepsAvailability.Installed) {
                emit(null)
                return@collect
            }
            if (isFirst) emit(Load.Loading)
            isFirst = false
            emit(readSteps(period, settings.goal, firstStepsDay(connectedOn)))
        }
    }

    private suspend fun readSteps(period: ProgressPeriod, goal: Int, firstDay: LocalDate): Load<StepsHistory>? {
        // Taken back in Health Connect: the card on Home explains it.
        if (stepsSource.isAllowed() == false) return null
        val dates = stepsToRead(period.dates, period.before, firstDay, period.today)
        val perDay = (if (dates == null) emptyMap() else stepsSource.read(dates.from, dates.to)) ?: return Load.Failed
        return Load.Ready(StepsHistory(perDay, goal, firstDay))
    }

    private fun <T : Any> Flow<T?>.asLoad(): Flow<Load<T>> =
        map { if (it == null) Load.Failed else Load.Ready(it) }.onStart { emit(Load.Loading) }

    /** Starts at the current period again. */
    fun setRange(range: ProgressRange) = period.update { it.copy(range = range, back = 0) }

    fun goBack() = period.update { it.copy(back = it.back + 1) }

    fun goForward() = period.update { it.copy(back = (it.back - 1).coerceAtLeast(0)) }

    fun goToToday() = period.update { it.copy(back = 0) }

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        period.update { it.copy(today = LocalDate.now(clock)) }
        timesOpened.update { it + 1 }
    }
}
