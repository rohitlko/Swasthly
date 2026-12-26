package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.amount
import com.rohitlko.swasthly.data.food.isDishKey
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.data.food.toEntry
import com.rohitlko.swasthly.data.gym.matching
import com.rohitlko.swasthly.domain.SearchableFood
import com.rohitlko.swasthly.domain.productBarcode
import com.rohitlko.swasthly.domain.searchFoods
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

private const val MAX_RECENT_FOODS = 10

data class FoodChoice(
    val key: String,
    val name: String,
    /** Per serving for the user's own dishes, otherwise per 100 g. */
    val calories: Double,
    val isDish: Boolean = false,
    /** What the user chose for a dish. */
    val picture: String? = null,
    /** The amount of last time, which can be added in one tap. */
    val last: FoodAmount? = null,
)

/** Just added in one tap, and can still be taken back. */
data class AddedFood(
    /** The food's or saved meal's key in the list. */
    val key: String,
    val name: String,
    val entryIds: List<String>,
)

data class FoodSearchState(
    val query: String = "",
    /** Set if the query is the number under a barcode. */
    val barcode: String? = null,
    /** False when picking a food for a dish or a saved meal. */
    val isLogging: Boolean = true,
    /** Both are null when not logging. */
    val day: LocalDate? = null,
    val today: LocalDate? = null,
    val meal: Meal = Meal.Snack,
    /** Everything already in the diary for that day. */
    val dayFoods: List<FoodEntry> = emptyList(),
    /** Everything while the query is empty, otherwise just what matches. */
    val meals: List<SavedMeal> = emptyList(),
    val dishes: List<FoodChoice> = emptyList(),
    val recent: List<FoodChoice> = emptyList(),
    /** Null until the first search has finished. */
    val results: List<FoodChoice>? = null,
    /** What the user chose for dishes, by food key. */
    val pictures: Map<String, String> = emptyMap(),
    val added: AddedFood? = null,
    @StringRes val addError: Int? = null,
) {
    val mealFoods: List<FoodEntry> get() = dayFoods.filter { it.meal == meal }
}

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
    private val day: LocalDate? = savedState.get<String>(ARG_DAY)?.let(LocalDate::parse)

    private var allDishes: List<Dish> = emptyList()
    private var allMeals: List<SavedMeal> = emptyList()
    private var recentEntries: List<FoodEntry> = emptyList()

    var state by mutableStateOf(
        FoodSearchState(
            isLogging = target == null,
            day = day,
            today = day?.let { LocalDate.now(clock) },
            meal = Meal.entries.find { it.key == savedState.get<String>(ARG_MEAL) } ?: Meal.Snack,
        ),
    )
        private set

    private var searching: Job? = null

    init {
        val userId = authRepository.user.value?.id
        if (userId != null) {
            viewModelScope.launch {
                recentEntries = foodLogRepository.recent(userId)
                showMyFood()
            }
            if (day != null) {
                viewModelScope.launch {
                    foodLogRepository.observeDay(userId, day).collect { state = state.copy(dayFoods = it.orEmpty()) }
                }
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
            pictures = allDishes.pictures(),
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
            // With the dish as it is now.
            allDishes.find { it.key == foodKey }?.let { it.toChoice().copy(last = it.amountLike(this).takeIf { state.isLogging }) }
        } else {
            grams?.let { FoodChoice(foodKey, name, nutrients.calories / it * 100, last = toAmount().takeIf { state.isLogging }) }
        }

    /** Null if the dish can't be measured that way any more. */
    private fun Dish.amountLike(entry: FoodEntry): FoodAmount? {
        val food = toFood()
        if (entry.portion == null) return food.amount(null, entry.quantity)
        return food.portions.find { it.label == entry.portion }?.let { food.amount(it, entry.quantity) }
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

    fun onMealChange(meal: Meal) {
        state = state.copy(meal = meal)
    }

    /** Adds the same amount as last time. */
    fun quickAdd(food: FoodChoice) {
        food.last?.let { add(food.key, food.name, listOf(it)) }
    }

    /** Adds every food in the meal at once. */
    fun addMeal(saved: SavedMeal) = add(saved.key, saved.name, saved.items)

    private fun add(key: String, name: String, foods: List<FoodAmount>) {
        val userId = authRepository.user.value?.id ?: return
        val date = day ?: return
        // A second tap is a mistake as long as the first one can be undone.
        if (state.added?.key == key) return
        val now = clock.millis()
        // One millisecond apart, so they stay in order.
        val entries = foods.mapIndexed { i, food -> food.toEntry(date, state.meal, now + i, UUID.randomUUID().toString()) }
        val added = AddedFood(key, name, entries.map { it.id })
        state = state.copy(added = added, addError = null)
        viewModelScope.launch {
            if (foodLogRepository.addAll(userId, entries)) return@launch
            state = state.copy(added = state.added.takeIf { it != added }, addError = R.string.error_save)
        }
    }

    fun undoAdd() {
        val userId = authRepository.user.value?.id ?: return
        val added = state.added ?: return
        state = state.copy(added = null, addError = null)
        added.entryIds.forEach { id ->
            viewModelScope.launch {
                if (!foodLogRepository.delete(userId, id)) state = state.copy(addError = R.string.error_save)
            }
        }
    }

    /** The time to undo is over. */
    fun forgetAdded(added: AddedFood) {
        if (state.added == added) state = state.copy(added = null)
    }
}

/** For the list, where a food could have the same id. */
internal val SavedMeal.key: String get() = "meal:$id"

private fun Dish.toChoice() = FoodChoice(key, name, perServing.calories, isDish = true, picture = picture)

private fun <T> List<T>.matching(query: String, id: (T) -> String, name: (T) -> String): List<T> {
    if (query.isBlank()) return this
    val byId = associateBy(id)
    return searchFoods(map { SearchableFood(id(it), name(it), 0.0, "") }, query).mapNotNull { byId[it.key] }
}
