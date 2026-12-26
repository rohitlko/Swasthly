package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.settings.CalorieSettingsRepository
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.calendarOf
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.domain.weekOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

/** Every day loaded so far, so a day that slides away keeps its food. */
data class FoodDays(
    /** A day that isn't in here isn't known. A day without food has an empty list. */
    val foods: Map<LocalDate, List<FoodEntry>> = emptyMap(),
    /** From workouts, and only loaded when [addsBurnt] is on. Not in here if it isn't known. */
    val burnt: Map<LocalDate, Int> = emptyMap(),
    /** Null while loading, or if loading failed. */
    val addsBurnt: Boolean? = null,
    val failed: Set<LocalDate> = emptySet(),
) {
    fun eatenOn(day: LocalDate): Nutrients? = foods[day]?.map { it.nutrients }?.total()

    /** Null when a number is missing. A wrong number would be worse than none. */
    fun caloriesOn(day: LocalDate, target: Int): CaloriesLeft? {
        val eaten = eatenOn(day) ?: return null
        val adds = addsBurnt ?: return null
        val burnt = if (adds) burnt[day] ?: return null else 0
        return CaloriesLeft(target, eaten.calories.roundToInt(), burnt, adds)
    }
}

data class FoodDayState(
    val shown: ShownDay,
    val isCalendarOpen: Boolean = false,
    val days: FoodDays = FoodDays(),
    /** Just deleted, and can still be brought back. */
    val deleted: FoodEntry? = null,
    @StringRes val error: Int? = null,
)

/** The food diary: one day, the week around it and, once the calendar is open, a month. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FoodDayViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val foodLogRepository: FoodLogRepository,
    private val gymRepository: GymRepository,
    private val settingsRepository: CalorieSettingsRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class Page(val shown: ShownDay, val isCalendarOpen: Boolean = false)
    private data class Message(val deleted: FoodEntry? = null, @StringRes val error: Int? = null)

    private val page = MutableStateFlow(Page(ShownDay(LocalDate.now(clock))))
    private val message = MutableStateFlow(Message())

    /** Kept while another page is on top, so nothing flickers when the user comes back. */
    private var loaded: Pair<String, FoodDays>? = null
    private var copying: Job? = null

    val state: StateFlow<FoodDayState> =
        authRepository.user.map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId -> if (userId == null) flowOf(FoodDays()) else daysOf(userId) }
            .let { combine(page, it, message) { page, days, message ->
                FoodDayState(page.shown, page.isCalendarOpen, days, message.deleted, message.error)
            } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoodDayState(page.value.shown))

    private fun daysOf(userId: String): Flow<FoodDays> =
        settingsRepository.observeAddsBurnt(userId).distinctUntilChanged().flatMapLatest { addsBurnt ->
            // Whole weeks, so moving a day further mostly reads nothing new. The week before is there
            // for the seven rings and for copying a meal.
            val week = page.map { page ->
                val days = weekOf(page.shown.day)
                days.first().minusWeeks(1)..days.last()
            }
            val month = page.map { page ->
                calendarOf(page.shown.month).takeIf { page.isCalendarOpen }?.let { it.first()..it.last() }
            }
            val start = loaded?.takeIf { it.first == userId }?.second ?: FoodDays()
            merge(
                week.distinctUntilChanged().flatMapLatest { observe(userId, it, addsBurnt == true) },
                month.distinctUntilChanged().flatMapLatest {
                    if (it == null) emptyFlow() else observe(userId, it, addsBurnt == true)
                },
            )
                .scan(start.copy(addsBurnt = addsBurnt)) { days, change -> change(days) }
                .onEach { loaded = userId to it }
        }

    private fun observe(
        userId: String,
        range: ClosedRange<LocalDate>,
        needsBurnt: Boolean,
    ): Flow<(FoodDays) -> FoodDays> {
        val dates = generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.endInclusive }.toList()
        val gym = if (needsBurnt) gymRepository.observeDays(userId, range.start, range.endInclusive) else flowOf(emptyList())
        return combine(foodLogRepository.observeDays(userId, range.start, range.endInclusive), gym) { food, workouts ->
            { days ->
                if (food == null) {
                    days.copy(failed = days.failed + dates)
                } else {
                    val byDay = food.groupBy { it.day }
                    days.copy(
                        foods = days.foods + dates.associateWith { byDay[it].orEmpty().sortedBy { food -> food.createdAtMillis } },
                        burnt = days.burnt - dates.toSet() + burntOn(dates, workouts),
                        failed = days.failed - dates.toSet(),
                    )
                }
            }
        }
    }

    private fun burntOn(dates: List<LocalDate>, workouts: List<SavedDay>?): Map<LocalDate, Int> {
        val byDay = workouts?.associateBy { it.date } ?: return emptyMap()
        return buildMap {
            dates.forEach { date ->
                val started = byDay[date]?.takeIf { day -> day.exercises.any { it.isStarted } }
                // A workout without an estimate isn't the same as nothing burnt.
                (if (started == null) 0 else started.calories)?.let { put(date, it) }
            }
        }
    }

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() = page.update { it.copy(shown = it.shown.copy(today = LocalDate.now(clock))) }

    fun choose(day: LocalDate) {
        message.update { it.copy(error = null) }
        page.update { it.copy(shown = it.shown.choose(day)) }
    }

    fun moveMonth(by: Long) = page.update { it.copy(shown = it.shown.moveMonth(by)) }

    fun openCalendar(isOpen: Boolean) = page.update { it.copy(isCalendarOpen = isOpen) }

    fun delete(entry: FoodEntry) {
        message.value = Message(deleted = entry)
        change { userId ->
            foodLogRepository.delete(userId, entry.id).also { isDeleted ->
                if (!isDeleted) message.update { if (it.deleted == entry) Message() else it }
            }
        }
    }

    /** Saved under the same id, so it gets its old place back. */
    fun undoDelete() {
        val entry = message.value.deleted ?: return
        message.value = Message()
        change { userId -> foodLogRepository.save(userId, entry) }
    }

    /** The time to undo is over. */
    fun forgetDeleted(entry: FoodEntry) = message.update { if (it.deleted == entry) it.copy(deleted = null) else it }

    /** Adds what was eaten for this meal the day before. */
    fun copyFromDayBefore(meal: Meal) {
        val day = page.value.shown.day
        val foods = state.value.days.foods[day.minusDays(1)].orEmpty().filter { it.meal == meal }
        if (foods.isEmpty() || copying?.isActive == true) return
        val now = clock.millis()
        message.update { it.copy(error = null) }
        copying = change { userId ->
            foodLogRepository.addAll(
                userId,
                foods.mapIndexed { index, food -> food.copy(id = "", day = day, createdAtMillis = now + index) },
            )
        }
    }

    private fun change(action: suspend (userId: String) -> Boolean): Job? {
        val userId = authRepository.user.value?.id ?: return null
        return viewModelScope.launch {
            if (!action(userId)) message.update { it.copy(error = R.string.error_save) }
        }
    }
}
