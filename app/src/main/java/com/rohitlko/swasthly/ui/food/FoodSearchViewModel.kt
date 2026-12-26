package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.isDishKey
import com.rohitlko.swasthly.data.food.toEntry
import com.rohitlko.swasthly.domain.SearchableFood
import com.rohitlko.swasthly.domain.productBarcode
import com.rohitlko.swasthly.domain.searchFoods
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

private const val MAX_RECENT_FOODS = 10

data class FoodChoice(
    val key: String,
    val name: String,
    /** Per serving for the user's own dishes, otherwise per 100 g. */
    val calories: Double,
    val isDish: Boolean = false,
)

data class FoodSearchState(
    val query: String = "",
    /** Set if the query is the number under a barcode. */
    val barcode: String? = null,
    /** False when picking a food for a dish or a saved meal. */
    val isLogging: Boolean = true,
    /** Everything while the query is empty, otherwise just what matches. */
    val meals: List<SavedMeal> = emptyList(),
    val dishes: List<FoodChoice> = emptyList(),
    val recent: List<FoodChoice> = emptyList(),
    /** Null until the first search has finished. */
    val results: List<FoodChoice>? = null,
    val isAddingMeal: Boolean = false,
    @StringRes val addError: Int? = null,
    val isDone: Boolean = false,
)

@HiltViewModel
class FoodSearchViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val myFoodRepository: MyFoodRepository,
    private val clock: Clock,
) : ViewModel() {

    private val target: String? = savedState[ARG_TARGET]
    private val day: String? = savedState[ARG_DAY]
    private val meal: Meal = Meal.entries.find { it.key == savedState.get<String>(ARG_MEAL) } ?: Meal.Snack

    private var allDishes: List<Dish> = emptyList()
    private var allMeals: List<SavedMeal> = emptyList()
    private var recentEntries: List<FoodEntry> = emptyList()

    var state by mutableStateOf(FoodSearchState(isLogging = target == null))
        private set

    private var searching: Job? = null

    init {
        val userId = authRepository.user.value?.id
        if (userId != null) {
            viewModelScope.launch {
                recentEntries = foodLogRepository.recent(userId)
                showMyFood()
            }
            // A dish can't be an ingredient of another dish.
            if (target != TARGET_DISH) viewModelScope.launch { observeMyFood(userId) }
        }
    }

    private suspend fun observeMyFood(userId: String) {
        // Searching the built-in foods still works if these can't be loaded.
        combine(
            myFoodRepository.observeDishes(userId),
            myFoodRepository.observeMeals(userId),
        ) { dishes, meals -> dishes.orEmpty() to meals.orEmpty() }.collect { (dishes, meals) ->
            allDishes = dishes
            allMeals = if (target == null) meals.map { it.withCurrent(dishes) } else emptyList()
            showMyFood()
        }
    }

    private fun showMyFood() {
        state = state.copy(
            meals = allMeals.matching(state.query, { it.id }, { it.name }),
            dishes = allDishes.matching(state.query, { it.id }, { it.name }).map { it.toChoice() },
            recent = recentEntries
                .distinctBy { it.foodKey }
                .mapNotNull { entry -> entry.toChoice() }
                .take(MAX_RECENT_FOODS),
        )
    }

    /** Null for a dish that was deleted or can't be used here. */
    private fun FoodEntry.toChoice(): FoodChoice? =
        if (isDishKey(foodKey)) {
            allDishes.find { it.key == foodKey }?.toChoice()
        } else {
            grams?.let { FoodChoice(foodKey, name, nutrients.calories / it * 100) }
        }

    fun onQueryChange(value: String) {
        state = state.copy(query = value, barcode = productBarcode(value))
        showMyFood()
        searching?.cancel()
        if (value.isBlank()) {
            state = state.copy(results = null)
            return
        }
        searching = viewModelScope.launch {
            val found = foodRepository.search(value)
            state = state.copy(results = found.map { FoodChoice(it.key, it.name, it.caloriesPer100g) })
        }
    }

    /** Adds every food in the meal at once. */
    fun addMeal(saved: SavedMeal) {
        val userId = authRepository.user.value?.id ?: return
        val date = LocalDate.parse(day ?: return)
        if (state.isAddingMeal || state.isDone) return
        state = state.copy(isAddingMeal = true, addError = null)
        val now = clock.millis()
        // One millisecond apart, so they stay in order.
        val entries = saved.items.mapIndexed { i, item -> item.toEntry(date, meal, now + i) }
        viewModelScope.launch {
            val added = foodLogRepository.addAll(userId, entries)
            state = state.copy(
                isAddingMeal = false,
                isDone = added,
                addError = R.string.error_save.takeUnless { added },
            )
        }
    }
}

private fun Dish.toChoice() = FoodChoice(key, name, perServing.calories, isDish = true)

private fun <T> List<T>.matching(query: String, id: (T) -> String, name: (T) -> String): List<T> {
    if (query.isBlank()) return this
    val byId = associateBy(id)
    return searchFoods(map { SearchableFood(id(it), name(it), 0.0, "") }, query).mapNotNull { byId[it.key] }
}
