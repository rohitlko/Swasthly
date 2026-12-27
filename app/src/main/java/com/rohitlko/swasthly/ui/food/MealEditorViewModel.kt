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
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.MAX_MEAL_ITEMS
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.SavedMeal
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.data.food.toAmount
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class MealEditorState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
    val name: String = "",
    val items: List<FoodAmount> = emptyList(),
    /** What the user chose for dishes, by food key. */
    val pictures: Map<String, String> = emptyMap(),
    val hasChanges: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val itemsError: Int? = null,
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
)

/** Starts empty, from a saved meal, or from a meal in the diary. */
@HiltViewModel
class MealEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val myFoodRepository: MyFoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val clock: Clock,
) : ViewModel(), FoodPicking {

    private val mealId: String? = savedState[ARG_ID]
    private val diaryDay: String? = savedState[ARG_DAY]
    private val diaryMeal: String? = savedState[ARG_MEAL]
    private var original: SavedMeal? = null

    var state by mutableStateOf(
        MealEditorState(isEditing = mealId != null, isLoading = mealId != null || diaryDay != null),
    )
        private set

    init {
        authRepository.user.value?.id?.let { userId ->
            viewModelScope.launch {
                myFoodRepository.observeDishes(userId).collect { state = state.copy(pictures = it.pictures()) }
            }
        }
        viewModelScope.launch {
            val userId = authRepository.user.value?.id ?: return@launch
            if (mealId != null) {
                loadMeal(userId, mealId)
            } else if (diaryDay != null) {
                loadFromDiary(userId, LocalDate.parse(diaryDay))
            }
        }
    }

    private suspend fun loadMeal(userId: String, id: String) {
        val dishes = myFoodRepository.observeDishes(userId).first().orEmpty()
        val meal = myFoodRepository.observeMeals(userId).first()?.find { it.id == id }?.withCurrent(dishes)
        original = meal
        state = state.copy(
            isLoading = false,
            hasFailed = meal == null,
            name = meal?.name.orEmpty(),
            items = meal?.items.orEmpty(),
        )
    }

    private suspend fun loadFromDiary(userId: String, day: LocalDate) {
        val entries = foodLogRepository.observeDay(userId, day).first()
        state = state.copy(
            isLoading = false,
            hasFailed = entries == null,
            items = entries.orEmpty().filter { it.meal.key == diaryMeal }.map { it.toAmount() },
        )
    }

    fun onNameChange(name: String) {
        state = state.copy(name = name, hasChanges = true, nameError = null)
    }

    override fun onPicked(amount: FoodAmount, index: Int?) = setItems(state.items.withPicked(amount, index))

    fun remove(index: Int) = setItems(state.items.filterIndexed { i, _ -> i != index })

    /** Undoes [remove]. */
    fun restore(food: FoodAmount, index: Int) = setItems(state.items.withRestored(food, index))

    private fun setItems(items: List<FoodAmount>) {
        state = state.copy(items = items, hasChanges = true, itemsError = null)
    }

    fun save() {
        val nameError = R.string.my_food_error_name.takeIf { state.name.isBlank() }
        val itemsError = when {
            state.items.isEmpty() -> R.string.meal_error_empty
            state.items.size > MAX_MEAL_ITEMS -> R.string.meal_error_too_many
            else -> null
        }
        state = state.copy(nameError = nameError, itemsError = itemsError)
        if (nameError != null || itemsError != null) return
        val meal = SavedMeal(
            id = original?.id.orEmpty(),
            name = state.name.trim(),
            items = state.items,
            createdAtMillis = original?.createdAtMillis ?: clock.millis(),
        )
        change { userId -> myFoodRepository.saveMeal(userId, meal) }
    }

    fun delete() {
        val id = original?.id ?: return
        change { userId -> myFoodRepository.deleteMeal(userId, id) }
    }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        if (state.isSaving) return
        state = state.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            val saved = action(userId)
            state = state.copy(
                isSaving = false,
                isDone = saved,
                saveError = R.string.error_save.takeUnless { saved },
            )
        }
    }
}
