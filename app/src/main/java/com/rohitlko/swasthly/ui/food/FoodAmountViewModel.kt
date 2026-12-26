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
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.FoodRepository
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.data.food.amount
import com.rohitlko.swasthly.data.food.isDishKey
import com.rohitlko.swasthly.data.food.toEntry
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.profile.parseNumber
import com.rohitlko.swasthly.domain.roundTo2Decimals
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
    /** False when picking a food for a dish or a saved meal. */
    val asksForMeal: Boolean = true,
    val meal: Meal = Meal.Snack,
    /** Null means grams. */
    val portion: Portion? = null,
    val quantity: String = "",
    @StringRes val amountError: Int? = null,
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
    /** The result when picking a food. Logged foods are saved instead. */
    val picked: FoodAmount? = null,
) {
    /** Null if the amount isn't usable. */
    val amount: FoodAmount?
        get() = parseNumber(quantity)?.let { food?.amount(portion, it) }

    val nutrients: Nutrients? get() = amount?.nutrients
}

/** For adding a food, changing an entry in the diary, or picking a food for a dish or saved meal. */
@HiltViewModel
class FoodAmountViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val myFoodRepository: MyFoodRepository,
    private val clock: Clock,
) : ViewModel() {

    /** Null when picking. */
    private val day: LocalDate? = savedState.get<String>(ARG_DAY)?.let(LocalDate::parse)
    private val pickedPortion: String? = savedState[ARG_PORTION]
    private val pickedQuantity: String? = savedState[ARG_QUANTITY]
    private val foodKey: String? = savedState[ARG_FOOD]
    private val entryId: String? = savedState[ARG_ENTRY]

    /** The entry being changed, or null when adding. */
    private var original: FoodEntry? = null

    var state by mutableStateOf(
        FoodAmountState(
            isEditing = entryId != null,
            asksForMeal = day != null,
            meal = Meal.entries.find { it.key == savedState.get<String>(ARG_MEAL) } ?: Meal.Snack,
        ),
    )
        private set

    init {
        viewModelScope.launch { if (entryId != null && day != null) loadEntry(entryId, day) else loadFood() }
    }

    private suspend fun loadFood() {
        val userId = authRepository.user.value?.id
        val food = when {
            foodKey == null || userId == null -> null
            isDishKey(foodKey) ->
                myFoodRepository.observeDishes(userId).first()?.find { it.key == foodKey }?.toFood()
            else -> foodRepository.find(foodKey)
                ?: foodLogRepository.recent(userId).find { it.foodKey == foodKey }?.toFood()
        }
        state = state.copy(food = food, hasFailed = food == null)
        if (food == null) return
        val portion = food.portions.find { it.label == pickedPortion }
        // Without a portion, the picked amount was in grams.
        val canKeepAmount = portion != null || (pickedPortion == null && food.per100g != null)
        if (pickedQuantity != null && canKeepAmount) {
            state = state.copy(portion = portion, quantity = pickedQuantity)
        } else {
            onPortionChange(food.portions.firstOrNull())
        }
    }

    private suspend fun loadEntry(id: String, day: LocalDate) {
        val userId = authRepository.user.value?.id
        val entry = userId?.let { foodLogRepository.observeDay(it, day).first() }?.find { it.id == id }
        if (entry == null) {
            state = state.copy(hasFailed = true)
            return
        }
        original = entry
        // A dish may have changed since, so its entry is worked out from what was logged.
        val food = foodRepository.find(entry.foodKey) ?: entry.toFood()
        val portion = food.portions.find { it.label == entry.portion }
        state = state.copy(
            food = food,
            meal = entry.meal,
            portion = portion,
            quantity = formatQuantity(if (portion == null) entry.grams ?: entry.quantity else entry.quantity),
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
        if (state.food == null || state.isDone) return
        val amount = state.amount
        if (amount == null) {
            state = state.copy(amountError = R.string.food_error_amount)
            return
        }
        if (day == null) {
            state = state.copy(picked = amount, isDone = true)
            return
        }
        val entry = amount.toEntry(
            id = original?.id.orEmpty(),
            day = day,
            meal = state.meal,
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

/** For foods that aren't in the built-in list: works it out from what was logged. */
private fun FoodEntry.toFood() = Food(
    key = foodKey,
    name = name,
    per100g = grams?.let { nutrients * (100 / it) },
    portions = portion?.let { listOf(Portion(it, grams?.div(quantity), nutrients * (1 / quantity))) }.orEmpty(),
)

/** At most two decimals, and none when they aren't needed: 1, 1.5, 0.25. */
internal fun formatQuantity(value: Double): String =
    BigDecimal.valueOf(roundTo2Decimals(value)).stripTrailingZeros().toPlainString()
