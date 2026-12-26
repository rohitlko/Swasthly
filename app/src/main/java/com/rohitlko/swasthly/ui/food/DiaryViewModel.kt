package com.rohitlko.swasthly.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.total
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class DiaryState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val entries: List<FoodEntry>? = null,
    /** What the user chose for dishes, by food key. */
    val pictures: Map<String, String> = emptyMap(),
) {
    val total: Nutrients get() = entries.orEmpty().map { it.nutrients }.total()
}

/** Today's food, for the Today screen. The food diary has its own [FoodDayViewModel]. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val foodLogRepository: FoodLogRepository,
    private val myFoodRepository: MyFoodRepository,
    private val clock: Clock,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))

    val state: StateFlow<DiaryState> =
        combine(authRepository.user.map { it?.id }, today, ::Pair)
            .distinctUntilChanged()
            .flatMapLatest { (userId, today) ->
                val loading = DiaryState(today)
                if (userId == null) return@flatMapLatest flowOf(loading)
                // The food doesn't wait for the pictures.
                val pictures = myFoodRepository.observeDishes(userId).map { it.pictures() }.onStart { emit(emptyMap()) }
                combine(foodLogRepository.observeDay(userId, today), pictures) { entries, chosen ->
                    loading.copy(isLoading = false, entries = entries, pictures = chosen)
                }.onStart { emit(loading) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiaryState(today.value))

    /** Call when the app is opened again: it may be a new day. */
    fun refreshDay() {
        today.value = LocalDate.now(clock)
    }

    fun suggestedMeal(): Meal = Meal.suggestedAt(LocalTime.now(clock))
}
