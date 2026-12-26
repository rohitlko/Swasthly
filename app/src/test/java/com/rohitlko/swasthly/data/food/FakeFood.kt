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
    portions = listOf(Portion("1 cup", 240.0), Portion("1 tablespoon", 15.0)),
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
        searchFoods(foods.map { SearchableFood(it.key, it.name, it.per100g.calories, "") }, query)

    override suspend fun find(key: String) = foods.find { it.key == key }
}

class FakeFoodLogRepository(vararg entries: FoodEntry) : FoodLogRepository {
    /** One user is enough here, except that others see nothing. */
    val entries = MutableStateFlow(entries.toList())
    var acceptsSaves = true

    override fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?> =
        entries.map { all -> all.filter { userId == "me" && it.day == day } }

    override suspend fun recent(userId: String) = entries.value.sortedByDescending { it.createdAtMillis }

    override suspend fun save(userId: String, entry: FoodEntry): Boolean {
        if (!acceptsSaves) return false
        val saved = if (entry.id.isEmpty()) entry.copy(id = "new${entries.value.size}") else entry
        entries.value = entries.value.filter { it.id != saved.id } + saved
        return true
    }

    override suspend fun delete(userId: String, entryId: String): Boolean {
        if (acceptsSaves) entries.value = entries.value.filter { it.id != entryId }
        return acceptsSaves
    }
}
