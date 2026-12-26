package com.rohitlko.swasthly.ui.food

import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.settings.CalorieSettingsRepository
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.total
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

/** Loads food together with the burnt calories, if the user counts those. */
@OptIn(ExperimentalCoroutinesApi::class)
class FoodDaysLoader @Inject constructor(
    private val foodLogRepository: FoodLogRepository,
    private val gymRepository: GymRepository,
    private val settingsRepository: CalorieSettingsRepository,
) {
    fun observeDay(userId: String, day: LocalDate): Flow<FoodDays> =
        settingsRepository.observeAddsBurnt(userId).distinctUntilChanged().flatMapLatest { addsBurnt ->
            observe(userId, day..day, addsBurnt == true).map { it(FoodDays(addsBurnt = addsBurnt)) }
        }

    /** Each value puts the newest food and workouts of these days in place. */
    fun observe(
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
}
