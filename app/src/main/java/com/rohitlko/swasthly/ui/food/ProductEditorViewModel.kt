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
import com.rohitlko.swasthly.data.food.MAX_FOOD_GRAMS
import com.rohitlko.swasthly.data.food.MyProductsRepository
import com.rohitlko.swasthly.data.food.Product
import com.rohitlko.swasthly.data.food.ProductDatabase
import com.rohitlko.swasthly.data.food.ProductLookup
import com.rohitlko.swasthly.data.food.isPossiblePer100g
import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.ui.profile.parseNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Offline, Firestore can take long to say that it has nothing. */
internal const val OWN_PRODUCT_WAIT_MILLIS = 3_000L

data class ProductForm(
    val name: String = "",
    val calories: String = "",
    val protein: String = "",
    val carbs: String = "",
    val fat: String = "",
    val servingGrams: String = "",
    val packGrams: String = "",
    /** All optional. Empty means it isn't on the packet. */
    val more: Map<Nutrient, String> = emptyMap(),
) {
    /** What the user typed so far. Something missing counts as zero here. */
    val typed: Nutrients
        get() = Nutrients(
            calories = parseNumber(calories) ?: 0.0,
            protein = parseNumber(protein) ?: 0.0,
            carbs = parseNumber(carbs) ?: 0.0,
            fat = parseNumber(fat) ?: 0.0,
        )
}

/** What European packets have to list, besides the main four. Fibre is optional there. */
internal val PACKET_NUTRIENTS = listOf(Nutrient.SaturatedFat, Nutrient.Sugar, Nutrient.Fibre, Nutrient.Salt)

data class ProductEditorState(
    val barcode: String = "",
    val isLoading: Boolean = true,
    /** True if the user typed these numbers before, so they can be removed. */
    val isOwn: Boolean = false,
    val form: ProductForm = ProductForm(),
    val hasChanges: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val numbersError: Int? = null,
    @StringRes val moreError: Int? = null,
    @StringRes val weightError: Int? = null,
    @StringRes val saveError: Int? = null,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
)

/** The numbers from a packet, for products that are missing or wrong in Open Food Facts. */
@HiltViewModel
class ProductEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val myProducts: MyProductsRepository,
    private val productDatabase: ProductDatabase,
) : ViewModel() {

    private val barcode: String = savedState.get<String>(ARG_BARCODE).orEmpty()
    private var originalForm = ProductForm()

    /** Vitamins and minerals that were known already, and that the form doesn't show. */
    private var hidden: Map<Nutrient, Double> = emptyMap()

    var state by mutableStateOf(ProductEditorState(barcode))
        private set

    init {
        viewModelScope.launch {
            val userId = authRepository.user.value?.id ?: return@launch
            val own = withTimeoutOrNull(OWN_PRODUCT_WAIT_MILLIS) { myProducts.observe(userId, barcode).first() }
            val known = productDatabase.remembered(barcode)
            val product = own ?: (known as? ProductLookup.Found)?.product
            hidden = product?.per100g?.more.orEmpty() - PACKET_NUTRIENTS.toSet()
            originalForm = product?.toForm() ?: ProductForm(name = (known as? ProductLookup.Incomplete)?.name.orEmpty())
            state = state.copy(isLoading = false, isOwn = own != null, form = originalForm)
        }
    }

    fun onChange(form: ProductForm) {
        state = state.copy(
            form = form,
            hasChanges = form != originalForm,
            nameError = null,
            numbersError = null,
            moreError = null,
            weightError = null,
        )
    }

    fun save() {
        val form = state.form
        val main = form.mainNutrients()
        val more = form.moreNutrients()
        val areWeightsFine = isWeight(form.servingGrams, MAX_FOOD_GRAMS) && isWeight(form.packGrams, MAX_FOOD_GRAMS)
        state = state.copy(
            nameError = R.string.my_food_error_name.takeIf { form.name.isBlank() },
            numbersError = R.string.product_error_numbers.takeIf { main == null },
            moreError = R.string.product_error_more.takeIf { more == null },
            weightError = R.string.dish_error_serving_weight.takeUnless { areWeightsFine },
        )
        if (form.name.isBlank() || main == null || more == null || !areWeightsFine) return
        val product = Product(
            barcode = barcode,
            name = form.name.trim(),
            per100g = main.copy(more = more + hidden),
            servingGrams = parseNumber(form.servingGrams),
            packGrams = parseNumber(form.packGrams),
        )
        change { userId -> myProducts.save(userId, product) }
    }

    /** Goes back to the numbers from Open Food Facts, if it has any. */
    fun delete() = change { userId -> myProducts.delete(userId, barcode) }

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

/** Null if a number is missing or can't be right. */
private fun ProductForm.mainNutrients(): Nutrients? = Nutrients(
    calories = parseNumber(calories) ?: return null,
    protein = parseNumber(protein) ?: return null,
    carbs = parseNumber(carbs) ?: return null,
    fat = parseNumber(fat) ?: return null,
).takeIf { it.isPossiblePer100g() }

/** Without the empty ones. Null if one can't be right. */
private fun ProductForm.moreNutrients(): Map<Nutrient, Double>? = more.filterValues { it.isNotBlank() }
    .mapValues { (_, text) -> parseNumber(text)?.takeIf { it in 0.0..100.0 } ?: return null }

private fun Product.toForm() = ProductForm(
    name = name,
    calories = formatQuantity(per100g.calories),
    protein = formatQuantity(per100g.protein),
    carbs = formatQuantity(per100g.carbs),
    fat = formatQuantity(per100g.fat),
    servingGrams = servingGrams?.let(::formatQuantity).orEmpty(),
    packGrams = packGrams?.let(::formatQuantity).orEmpty(),
    more = per100g.more.filterKeys { it in PACKET_NUTRIENTS }.mapValues { formatQuantity(it.value) },
)
