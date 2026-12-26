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
import com.rohitlko.swasthly.data.food.Food
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import com.rohitlko.swasthly.data.food.MAX_FOOD_GRAMS
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.ui.profile.roundTo2Decimals
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class FoodAmountState(
    /** Null while loading, or if loading failed. */
    val food: Food? = null,
    val hasFailed: Boolean = false,
    val isEditing: Boolean = false,
    val meal: Meal = Meal.Snack,
    /** Null means grams. */
    val portion: Portion? = null,
    val quantity: String = "",
    @StringRes val amountError: Int? = null,
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    /** Null if the amount isn't usable. */
    val grams: Double?
        get() = parseNumber(quantity)
            ?.let { it * (portion?.grams ?: 1.0) }
            ?.takeIf { it > 0 && it <= MAX_FOOD_GRAMS }

    val nutrients: Nutrients?
        get() = grams?.let { grams -> food?.let { it.per100g * (grams / 100) } }
}

/** Used both for adding a food and for changing an entry in the diary. */
@HiltViewModel
class FoodAmountViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val clock: Clock,
) : ViewModel() {

    private val day: LocalDate = LocalDate.parse(savedState.get<String>(ARG_DAY)!!)
    private val foodKey: String? = savedState[ARG_FOOD]
    private val entryId: String? = savedState[ARG_ENTRY]

    /** The entry being changed, or null when adding. */
    private var original: FoodEntry? = null

    var state by mutableStateOf(
        FoodAmountState(
            isEditing = entryId != null,
            meal = Meal.entries.find { it.key == savedState.get<String>(ARG_MEAL) } ?: Meal.Snack,
        ),
    )
        private set

    init {
        viewModelScope.launch { if (entryId != null) loadEntry(entryId) else loadFood() }
    }

    private suspend fun loadFood() {
        val userId = authRepository.user.value?.id
        val food = foodKey?.let { key ->
            foodRepository.find(key)
                ?: userId?.let { foodLogRepository.recent(it) }?.find { it.foodKey == key }?.toFood()
        }
        state = state.copy(food = food, hasFailed = food == null)
        if (food != null) onPortionChange(food.portions.firstOrNull())
    }

    private suspend fun loadEntry(id: String) {
        val userId = authRepository.user.value?.id
        val entry = userId?.let { foodLogRepository.observeDay(it, day).first() }?.find { it.id == id }
        if (entry == null) {
            state = state.copy(hasFailed = true)
            return
        }
        original = entry
        val food = foodRepository.find(entry.foodKey) ?: entry.toFood()
        val portion = food.portions.find { it.label == entry.portion }
        state = state.copy(
            food = food,
            meal = entry.meal,
            portion = portion,
            quantity = formatQuantity(if (portion == null) entry.grams else entry.quantity),
        )
    }

    fun onMealChange(meal: Meal) {
        state = state.copy(meal = meal)
    }

    fun onPortionChange(portion: Portion?) {
        state = state.copy(
            portion = portion,
            quantity = if (portion == null) "100" else "1",
            amountError = null,
        )
    }

    fun onQuantityChange(value: String) {
        state = state.copy(quantity = value, amountError = null)
    }

    fun save() {
        val food = state.food ?: return
        val grams = state.grams
        val nutrients = state.nutrients
        if (grams == null || nutrients == null) {
            state = state.copy(amountError = R.string.food_error_amount)
            return
        }
        val entry = FoodEntry(
            id = original?.id.orEmpty(),
            day = day,
            meal = state.meal,
            foodKey = food.key,
            name = food.name,
            portion = state.portion?.label,
            quantity = parseNumber(state.quantity) ?: return,
            grams = grams,
            nutrients = nutrients.rounded(),
            createdAtMillis = original?.createdAtMillis ?: clock.millis(),
        )
        change { userId -> foodLogRepository.save(userId, entry) }
    }

    fun delete() {
        val id = original?.id ?: return
        change { userId -> foodLogRepository.delete(userId, id) }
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

/** For foods that aren't in the built-in list: works out 100 g from what was logged. */
private fun FoodEntry.toFood() = Food(
    key = foodKey,
    name = name,
    per100g = nutrients * (100 / grams),
    portions = portion?.let { listOf(Portion(it, grams / quantity)) }.orEmpty(),
)

private fun Nutrients.rounded() = Nutrients(
    calories = roundTo2Decimals(calories),
    protein = roundTo2Decimals(protein),
    carbs = roundTo2Decimals(carbs),
    fat = roundTo2Decimals(fat),
)

/** At most two decimals, and none when they aren't needed: 1, 1.5, 0.25. */
internal fun formatQuantity(value: Double): String =
    BigDecimal.valueOf(roundTo2Decimals(value)).stripTrailingZeros().toPlainString()
