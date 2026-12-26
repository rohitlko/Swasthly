package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.data.food.withMore
import com.rohitlko.swasthly.domain.EatenFood
import com.rohitlko.swasthly.domain.ShownDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** What was eaten on one day, or on the days of a week. */
data class LoadedNutrition(
    val from: LocalDate,
    val to: LocalDate,
    /** Null if it couldn't be loaded. */
    val foods: List<EatenFood>?,
    val daysWithFood: Int = 0,
    /** What the user chose for dishes, by food key. */
    val pictures: Map<String, String> = emptyMap(),
)

data class NutritionState(
    val shown: ShownDay,
    val isWeek: Boolean = false,
    /** Null while loading. */
    val loaded: LoadedNutrition? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NutritionViewModel @Inject constructor(
    savedState: SavedStateHandle,
    authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val myFoodRepository: MyFoodRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class Page(val shown: ShownDay, val isWeek: Boolean = false)

    private val page = MutableStateFlow(
        Page(ShownDay(LocalDate.now(clock)).choose(LocalDate.parse(savedState.get<String>(ARG_DAY)))),
    )

    val state: StateFlow<NutritionState> =
        combine(authRepository.user.map { it?.id }.distinctUntilChanged(), page, ::Pair)
            .flatMapLatest { (userId, page) ->
                val empty = NutritionState(page.shown, page.isWeek)
                if (userId == null) flowOf(empty)
                else load(userId, page).map { empty.copy(loaded = it) }.onStart { emit(empty) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NutritionState(page.value.shown))

    private fun load(userId: String, page: Page): Flow<LoadedNutrition> {
        val day = page.shown.day
        // Today isn't over yet, so it would pull the average down.
        val to = if (page.isWeek && page.shown.isToday) day.minusDays(1) else day
        val from = if (page.isWeek) to.minusDays(6) else to
        return combine(
            foodLogRepository.observeDays(userId, from, to),
            // The page doesn't wait for the dishes.
            myFoodRepository.observeDishes(userId).onStart { emit(null) },
            ::Pair,
        ).mapLatest { (entries, dishes) ->
            if (entries == null) return@mapLatest LoadedNutrition(from, to, null)
            val foods = foodRepository.withMore(
                entries.sortedByDescending { it.createdAtMillis }.map { it.toAmount() }, dishes.orEmpty(),
            )
            LoadedNutrition(
                from = from,
                to = to,
                foods = foods.map { EatenFood(it.foodKey, it.name, it.nutrients) },
                daysWithFood = entries.distinctBy { it.day }.size,
                pictures = dishes.pictures(),
            )
        }
    }

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() = page.update { it.copy(shown = it.shown.copy(today = LocalDate.now(clock))) }

    fun choose(day: LocalDate) = page.update { it.copy(shown = it.shown.choose(day)) }

    fun showWeek(isWeek: Boolean) = page.update { it.copy(isWeek = isWeek) }
}
