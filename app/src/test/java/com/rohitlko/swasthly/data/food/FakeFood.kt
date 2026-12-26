package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.SearchableFood
import com.rohitlko.swasthly.domain.searchFoods
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

val testDal = Food(
    key = "usda:1",
    name = "Dal",
    per100g = Nutrients(calories = 145.0, protein = 8.6, carbs = 19.17, fat = 4.31),
    portions = listOf(
        Portion("1 cup", 240.0, Nutrients(348.0, 20.64, 46.008, 10.344)),
        Portion("1 tablespoon", 15.0, Nutrients(21.75, 1.29, 2.8755, 0.6465)),
    ),
)

val testDalEntry = FoodEntry(
    id = "e1",
    day = LocalDate.of(2026, 12, 25),
    meal = Meal.Lunch,
    foodKey = testDal.key,
    name = testDal.name,
    portion = "1 cup",
    quantity = 1.5,
    grams = 360.0,
    nutrients = Nutrients(calories = 522.0, protein = 30.96, carbs = 69.01, fat = 15.52),
    createdAtMillis = 1,
)

class FakeFoodRepository(private vararg val foods: Food) : FoodRepository {
    override suspend fun search(query: String) =
        searchFoods(foods.map { SearchableFood(it.key, it.name, it.per100g?.calories ?: 0.0, "") }, query)

    override suspend fun find(key: String) = foods.find { it.key == key }

    override suspend fun more(keys: Collection<String>) =
        foods.filter { it.key in keys }.associate { it.key to it.per100g?.more.orEmpty() }
}

class FakeFoodLogRepository(vararg entries: FoodEntry) : FoodLogRepository {
    /** One user is enough here, except that others see nothing. */
    val entries = MutableStateFlow(entries.toList())
    var acceptsSaves = true

    override fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?> =
        entries.map { all -> all.filter { userId == "me" && it.day == day } }

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate): Flow<List<FoodEntry>?> =
        entries.map { all -> all.filter { userId == "me" && it.day in from..to } }

    override suspend fun recent(userId: String) = entries.value.sortedByDescending { it.createdAtMillis }

    override suspend fun save(userId: String, entry: FoodEntry): Boolean {
        if (!acceptsSaves) return false
        val saved = if (entry.id.isEmpty()) entry.copy(id = "new${entries.value.size}") else entry
        entries.value = entries.value.filter { it.id != saved.id } + saved
        return true
    }

    override suspend fun addAll(userId: String, entries: List<FoodEntry>): Boolean =
        entries.all { save(userId, it) }

    override suspend fun delete(userId: String, entryId: String): Boolean {
        if (acceptsSaves) entries.value = entries.value.filter { it.id != entryId }
        return acceptsSaves
    }
}

/** 2 servings of 300 g, with 600 calories in total. */
val testDish = Dish(
    id = "d1",
    name = "My poha",
    ingredients = listOf(testDalEntry.toAmount()),
    servings = 2.0,
    cookedGrams = 600.0,
    nutrients = Nutrients(calories = 600.0, protein = 20.0, carbs = 80.0, fat = 10.0),
    createdAtMillis = 1,
)

val testMeal = SavedMeal(
    id = "m1",
    name = "Usual lunch",
    items = listOf(
        testDalEntry.toAmount(),
        FoodAmount("dish:d1", "My poha", "1 serving", 2.0, 600.0, Nutrients(1.0, 1.0, 1.0, 1.0)),
    ),
    createdAtMillis = 1,
)

class FakeMyFoodRepository(
    dishes: List<Dish> = emptyList(),
    meals: List<SavedMeal> = emptyList(),
) : MyFoodRepository {
    val dishes = MutableStateFlow<List<Dish>?>(dishes)
    val meals = MutableStateFlow<List<SavedMeal>?>(meals)
    var acceptsSaves = true

    override fun observeDishes(userId: String): Flow<List<Dish>?> = dishes
    override fun observeMeals(userId: String): Flow<List<SavedMeal>?> = meals

    override suspend fun saveDish(userId: String, dish: Dish): Boolean {
        val saved = if (dish.id.isEmpty()) dish.copy(id = "new") else dish
        if (acceptsSaves) dishes.value = dishes.value.orEmpty().filter { it.id != saved.id } + saved
        return acceptsSaves
    }

    override suspend fun deleteDish(userId: String, dishId: String): Boolean {
        if (acceptsSaves) dishes.value = dishes.value?.filter { it.id != dishId }
        return acceptsSaves
    }

    override suspend fun saveMeal(userId: String, meal: SavedMeal): Boolean {
        val saved = if (meal.id.isEmpty()) meal.copy(id = "new") else meal
        if (acceptsSaves) meals.value = meals.value.orEmpty().filter { it.id != saved.id } + saved
        return acceptsSaves
    }

    override suspend fun deleteMeal(userId: String, mealId: String): Boolean {
        if (acceptsSaves) meals.value = meals.value?.filter { it.id != mealId }
        return acceptsSaves
    }
}

val testNoodles = Product(
    barcode = "8901058851298",
    name = "Maggi Noodles",
    per100g = Nutrients(calories = 437.0, protein = 10.4, carbs = 44.5, fat = 15.7),
    servingGrams = 70.0,
    packGrams = 280.0,
)

class FakeProductDatabase(var answer: ProductLookup = ProductLookup.NotFound) : ProductDatabase {
    override suspend fun lookUp(barcode: String) = answer
    override fun remembered(barcode: String) = answer
}

class FakeMyProductsRepository(product: Product? = null) : MyProductsRepository {
    val product = MutableStateFlow(product)
    var acceptsSaves = true

    override fun observe(userId: String, barcode: String): Flow<Product?> =
        product.map { own -> own?.takeIf { it.barcode == barcode } }

    override suspend fun save(userId: String, product: Product): Boolean {
        if (acceptsSaves) this.product.value = product
        return acceptsSaves
    }

    override suspend fun delete(userId: String, barcode: String): Boolean {
        if (acceptsSaves) product.value = null
        return acceptsSaves
    }
}
