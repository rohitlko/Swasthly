package com.rohitlko.swasthly.ui.food

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.rohitlko.swasthly.data.food.MyProductsRepository
import com.rohitlko.swasthly.data.food.Portion
import com.rohitlko.swasthly.data.food.Product
import com.rohitlko.swasthly.data.food.ProductDatabase
import com.rohitlko.swasthly.data.food.ProductLookup
import com.rohitlko.swasthly.data.food.amount
import com.rohitlko.swasthly.data.food.barcodeOf
import com.rohitlko.swasthly.data.food.isDishKey
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.data.food.toAmount
import com.rohitlko.swasthly.data.food.toEntry
import com.rohitlko.swasthly.data.food.withMore
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.next
import com.rohitlko.swasthly.domain.roundTo2Decimals
import com.rohitlko.swasthly.domain.valueOf
import com.rohitlko.swasthly.ui.profile.parseNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

data class FoodAmountState(
    /** Null while loading, or if loading failed. */
    val food: Food? = null,
    val hasFailed: Boolean = false,
    /** Set for packaged products, unless changing an entry in the diary. */
    val barcode: String? = null,
    /** Why a product has no numbers. */
    @StringRes val productProblem: Int? = null,
    val canRetry: Boolean = false,
    /** Then the credit has to be shown. */
    val isFromOpenFoodFacts: Boolean = false,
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
    /** The day it's logged on, or null when picking. */
    val day: LocalDate? = null,
    val days: FoodDays = FoodDays(),
    /** What the entry being changed had, which is already part of the day. */
    val caloriesBefore: Double = 0.0,
) {
    /** Null if the amount isn't usable. */
    val amount: FoodAmount?
        get() = parseNumber(quantity)?.let { food?.amount(portion, it) }

    val nutrients: Nutrients? get() = amount?.nutrients

    /** What's left of the day's [target] with this food. Null if something isn't known. */
    fun leftAfter(target: Int): Int? {
        val now = days.caloriesOn(day ?: return null, target) ?: return null
        val eaten = days.eatenOn(day)?.calories ?: return null
        val new = nutrients?.calories ?: return null
        // Rounded once, like on the Today screen.
        return now.left + now.eaten - (eaten - caloriesBefore + new).roundToInt()
    }

    /** The quantity one step up or down, or null if that isn't possible. */
    fun stepped(isUp: Boolean): String? {
        val step = if (portion == null) GRAMS_STEP else PORTION_STEP
        val next = (parseNumber(quantity) ?: return null) + if (isUp) step else -step
        return food?.amount(portion, next)?.let { formatQuantity(next) }
    }
}

private const val PORTION_STEP = 0.5
private const val GRAMS_STEP = 10.0

/** For adding a food, changing an entry in the diary, or picking a food for a dish or saved meal. */
@HiltViewModel
class FoodAmountViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val foodRepository: FoodRepository,
    private val foodLogRepository: FoodLogRepository,
    private val myFoodRepository: MyFoodRepository,
    private val myProducts: MyProductsRepository,
    private val productDatabase: ProductDatabase,
    private val loader: FoodDaysLoader,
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
            day = day,
            meal = Meal.entries.find { it.key == savedState.get<String>(ARG_MEAL) } ?: Meal.Snack,
        ),
    )
        private set

    private val watchingDay: Job? = authRepository.user.value?.id?.let { userId ->
        day?.let { day ->
            viewModelScope.launch { loader.observeDay(userId, day).collect { state = state.copy(days = it) } }
        }
    }

    init {
        viewModelScope.launch { if (entryId != null && day != null) loadEntry(entryId, day) else loadFood() }
    }

    private suspend fun loadFood() {
        val userId = authRepository.user.value?.id
        val barcode = foodKey?.let(::barcodeOf)
        if (userId != null && barcode != null) {
            loadProduct(userId, barcode)
            return
        }
        val food = when {
            foodKey == null || userId == null -> null
            isDishKey(foodKey) ->
                myFoodRepository.observeDishes(userId).first()?.find { it.key == foodKey }
                    ?.let { foodRepository.withMore(it) }?.toFood()
            else -> foodRepository.find(foodKey)
                ?: foodLogRepository.recent(userId).find { it.foodKey == foodKey }?.toFood()
        }
        if (food == null) state = state.copy(hasFailed = true) else show(food)
    }

    private fun show(food: Food) {
        val isFirst = state.food == null
        state = state.copy(food = food, hasFailed = false, productProblem = null, canRetry = false)
        if (isFirst) {
            chooseFirstAmount(food)
        } else if (state.portion != null) {
            // The numbers were corrected: keep the amount if its portion still exists.
            val portion = food.portions.find { it.label == state.portion?.label }
            if (portion != null) state = state.copy(portion = portion) else onPortionChange(food.portions.firstOrNull())
        }
    }

    private fun chooseFirstAmount(food: Food) {
        val portion = food.portions.find { it.label == pickedPortion }
        // Without a portion, the picked amount was in grams.
        val canKeepAmount = portion != null || (pickedPortion == null && food.per100g != null)
        if (pickedQuantity != null && canKeepAmount) {
            state = state.copy(portion = portion, quantity = pickedQuantity)
        } else {
            onPortionChange(food.portions.firstOrNull())
        }
    }

    /** The user's own numbers win. They can also change while this screen is open. */
    private suspend fun loadProduct(userId: String, barcode: String) {
        state = state.copy(barcode = barcode)
        var own = withTimeoutOrNull(OWN_PRODUCT_WAIT_MILLIS) { myProducts.observe(userId, barcode).first() }
        if (own != null) showOwn(own) else lookUp(userId, barcode)
        myProducts.observe(userId, barcode).collect { latest ->
            if (latest == own) return@collect
            own = latest
            if (latest != null) showOwn(latest) else lookUp(userId, barcode)
        }
    }

    private fun showOwn(product: Product) {
        state = state.copy(isFromOpenFoodFacts = false)
        show(product.toFood())
    }

    private suspend fun lookUp(userId: String, barcode: String) {
        val answer = productDatabase.lookUp(barcode)
        if (answer is ProductLookup.Found) {
            state = state.copy(isFromOpenFoodFacts = true)
            show(answer.product.toFood())
            return
        }
        // Without internet, a product that was logged lately still works.
        val logged = if (answer == ProductLookup.Failed) {
            foodLogRepository.recent(userId).find { it.foodKey == foodKey }?.toFood()
        } else {
            null
        }
        if (logged != null) {
            show(logged)
            return
        }
        state = state.copy(
            food = null,
            hasFailed = true,
            isFromOpenFoodFacts = false,
            canRetry = answer == ProductLookup.Failed,
            productProblem = when (answer) {
                ProductLookup.Failed -> R.string.product_offline
                is ProductLookup.Incomplete -> R.string.product_incomplete
                else -> R.string.product_not_found
            },
        )
    }

    fun retry() {
        val userId = authRepository.user.value?.id ?: return
        val barcode = state.barcode ?: return
        if (!state.canRetry) return
        state = state.copy(hasFailed = false, productProblem = null, canRetry = false)
        viewModelScope.launch { lookUp(userId, barcode) }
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
            caloriesBefore = entry.nutrients.calories,
            portion = portion,
            quantity = formatQuantity(if (portion == null) entry.grams ?: entry.quantity else entry.quantity),
        )
        if (isDishKey(entry.foodKey)) {
            val dishes = myFoodRepository.observeDishes(userId).first().orEmpty()
            val filled = foodRepository.withMore(listOf(entry.toAmount()), dishes).single()
            val dish = entry.copy(nutrients = filled.nutrients).toFood().copy(picture = dishes.pictures()[entry.foodKey])
            state = state.copy(food = dish, portion = dish.portions.find { it.label == state.portion?.label })
        }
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

    fun step(isUp: Boolean) {
        state.stepped(isUp)?.let(::onQuantityChange)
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
        // Or this food would count twice for a moment, before the page closes.
        watchingDay?.cancel()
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
