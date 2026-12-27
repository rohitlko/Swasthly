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
import com.rohitlko.swasthly.data.food.FoodAmount
import com.rohitlko.swasthly.data.food.MAX_DISH_CALORIES
import com.rohitlko.swasthly.data.food.MAX_DISH_GRAMS
import com.rohitlko.swasthly.data.food.MAX_DISH_SERVINGS
import com.rohitlko.swasthly.data.food.MAX_FOOD_GRAMS
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.rounded
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.total
import com.rohitlko.swasthly.ui.profile.parseNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

private const val MAX_TYPED_CALORIES = 10_000.0
private const val MAX_TYPED_GRAMS = 1_000.0

/** An editor that a food can be picked for. */
interface FoodPicking {
    /** Adds the food, or replaces the one at the index. */
    fun onPicked(amount: FoodAmount, index: Int?)
}

data class DishForm(
    val name: String = "",
    /** If false, the user types the numbers for one serving. */
    val usesIngredients: Boolean = true,
    val ingredients: List<FoodAmount> = emptyList(),
    val servings: String = "",
    val cookedGrams: String = "",
    val calories: String = "",
    val protein: String = "",
    val carbs: String = "",
    val fat: String = "",
    val servingGrams: String = "",
    /** An emoji. Null means the name decides. */
    val picture: String? = null,
) {
    val total: Nutrients get() = ingredients.map { it.nutrients }.total()

    /** What the user typed so far, for one serving. */
    val typed: Nutrients
        get() = Nutrients(
            calories = parseNumber(calories) ?: 0.0,
            protein = parseNumber(protein) ?: 0.0,
            carbs = parseNumber(carbs) ?: 0.0,
            fat = parseNumber(fat) ?: 0.0,
        )

    /** Null until the number of servings is usable. */
    val perServing: Nutrients?
        get() = parseNumber(servings)?.takeIf { it > 0 && it <= MAX_DISH_SERVINGS }?.let { total * (1 / it) }
}

data class DishErrors(
    @StringRes val name: Int? = null,
    @StringRes val ingredients: Int? = null,
    @StringRes val servings: Int? = null,
    @StringRes val weight: Int? = null,
    @StringRes val numbers: Int? = null,
    @StringRes val save: Int? = null,
)

data class DishEditorState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
    val form: DishForm = DishForm(),
    val hasChanges: Boolean = false,
    val errors: DishErrors = DishErrors(),
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
)

@HiltViewModel
class DishEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val myFoodRepository: MyFoodRepository,
    private val clock: Clock,
) : ViewModel(), FoodPicking {

    private val dishId: String? = savedState[ARG_ID]
    private var original: Dish? = null
    private var originalForm = DishForm()

    var state by mutableStateOf(DishEditorState(isEditing = dishId != null, isLoading = dishId != null))
        private set

    init {
        if (dishId != null) viewModelScope.launch { load(dishId) }
    }

    private suspend fun load(id: String) {
        val userId = authRepository.user.value?.id
        val dish = userId?.let { myFoodRepository.observeDishes(it).first() }?.find { it.id == id }
        original = dish
        originalForm = dish?.toForm() ?: DishForm()
        state = state.copy(isLoading = false, hasFailed = dish == null, form = originalForm)
    }

    fun onChange(form: DishForm) {
        state = state.copy(form = form, hasChanges = form != originalForm, errors = DishErrors())
    }

    override fun onPicked(amount: FoodAmount, index: Int?) =
        onChange(state.form.copy(ingredients = state.form.ingredients.withPicked(amount, index)))

    fun save() {
        val form = state.form
        val errors = form.check()
        state = state.copy(errors = errors)
        if (errors != DishErrors()) return
        val dish = form.toDish(original?.id.orEmpty(), original?.createdAtMillis ?: clock.millis())
        change { userId -> myFoodRepository.saveDish(userId, dish) }
    }

    fun delete() {
        val id = original?.id ?: return
        change { userId -> myFoodRepository.deleteDish(userId, id) }
    }

    private fun change(action: suspend (userId: String) -> Boolean) {
        val userId = authRepository.user.value?.id ?: return
        if (state.isSaving) return
        state = state.copy(isSaving = true, errors = DishErrors())
        viewModelScope.launch {
            val saved = action(userId)
            state = state.copy(
                isSaving = false,
                isDone = saved,
                errors = DishErrors(save = R.string.error_save.takeUnless { saved }),
            )
        }
    }
}

internal fun List<FoodAmount>.withPicked(amount: FoodAmount, index: Int?): List<FoodAmount> =
    if (index != null && index in indices) toMutableList().also { it[index] = amount } else this + amount

private fun DishForm.check(): DishErrors {
    val nameError = R.string.my_food_error_name.takeIf { name.isBlank() }
    if (usesIngredients) {
        return DishErrors(
            name = nameError,
            ingredients = when {
                ingredients.isEmpty() -> R.string.dish_error_ingredients
                total.calories > MAX_DISH_CALORIES -> R.string.dish_error_too_big
                else -> null
            },
            servings = R.string.dish_error_servings.takeIf { perServing == null },
            weight = R.string.dish_error_weight.takeUnless { isWeight(cookedGrams, MAX_DISH_GRAMS) },
        )
    }
    val areNumbersFine = parseNumber(calories).let { it != null && it in 0.0..MAX_TYPED_CALORIES } &&
        listOf(protein, carbs, fat).all { text ->
            text.isBlank() || parseNumber(text).let { it != null && it in 0.0..MAX_TYPED_GRAMS }
        }
    return DishErrors(
        name = nameError,
        numbers = R.string.dish_error_numbers.takeUnless { areNumbersFine },
        weight = R.string.dish_error_serving_weight.takeUnless { isWeight(servingGrams, MAX_FOOD_GRAMS) },
    )
}

/** The weight is optional. */
internal fun isWeight(text: String, highest: Double): Boolean =
    text.isBlank() || parseNumber(text).let { it != null && it > 0 && it <= highest }

/** Only for a form without errors. */
private fun DishForm.toDish(id: String, createdAtMillis: Long) = Dish(
    id = id,
    name = name.trim(),
    ingredients = if (usesIngredients) ingredients else emptyList(),
    servings = if (usesIngredients) parseNumber(servings) ?: 1.0 else 1.0,
    cookedGrams = parseNumber(if (usesIngredients) cookedGrams else servingGrams),
    nutrients = if (usesIngredients) {
        total.rounded()
    } else {
        typed
    },
    createdAtMillis = createdAtMillis,
    picture = picture,
)

private fun Dish.toForm(): DishForm {
    val weight = cookedGrams?.let(::formatQuantity).orEmpty()
    return if (ingredients.isEmpty()) {
        DishForm(
            name = name,
            usesIngredients = false,
            calories = formatQuantity(nutrients.calories),
            protein = formatQuantity(nutrients.protein),
            carbs = formatQuantity(nutrients.carbs),
            fat = formatQuantity(nutrients.fat),
            servingGrams = weight,
            picture = picture,
        )
    } else {
        DishForm(
            name = name,
            ingredients = ingredients,
            servings = formatQuantity(servings),
            cookedGrams = weight,
            picture = picture,
        )
    }
}
