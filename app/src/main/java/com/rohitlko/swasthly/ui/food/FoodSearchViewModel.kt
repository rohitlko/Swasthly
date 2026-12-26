package com.rohitlko.swasthly.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val MAX_RECENT_FOODS = 10

data class FoodChoice(val key: String, val name: String, val caloriesPer100g: Double)

data class FoodSearchState(
    val query: String = "",
    val recent: List<FoodChoice> = emptyList(),
    /** Null until the first search has finished. */
    val results: List<FoodChoice>? = null,
)

@HiltViewModel
class FoodSearchViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
) : ViewModel() {

    var state by mutableStateOf(FoodSearchState())
        private set

    private var searching: Job? = null

    init {
        viewModelScope.launch {
            val userId = authRepository.user.value?.id ?: return@launch
            val recent = foodLogRepository.recent(userId)
                .distinctBy { it.foodKey }
                .take(MAX_RECENT_FOODS)
                .map { FoodChoice(it.foodKey, it.name, it.nutrients.calories / it.grams * 100) }
            state = state.copy(recent = recent)
        }
    }

    fun onQueryChange(value: String) {
        state = state.copy(query = value)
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
}
