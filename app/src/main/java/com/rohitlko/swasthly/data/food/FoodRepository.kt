package com.rohitlko.swasthly.data.food

import com.rohitlko.swasthly.domain.Nutrient
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.SearchableFood
import com.rohitlko.swasthly.domain.searchFoods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val USDA_PREFIX = "usda:"

data class Portion(
    val label: String,
    /** Null if the weight isn't known, which only happens for the user's own dishes. */
    val grams: Double?,
    val nutrients: Nutrients,
)

data class Food(
    /** Says where the food comes from, such as "usda:41305050", "dish:<id>" or "barcode:<number>". */
    val key: String,
    val name: String,
    /** Null if the weight isn't known, so it can't be logged in grams. */
    val per100g: Nutrients?,
    val portions: List<Portion>,
    /** The emoji the user chose for a dish. */
    val picture: String? = null,
)

interface FoodRepository {
    suspend fun search(query: String): List<SearchableFood>

    /** Null if the food isn't in the built-in list. */
    suspend fun find(key: String): Food?

    /** Fibre, vitamins and so on per 100 g, for those of the foods that are in the built-in list. */
    suspend fun more(keys: Collection<String>): Map<String, Map<Nutrient, Double>>
}

/** The built-in USDA foods. Works without internet. */
@Singleton
class BuiltInFoodRepository @Inject constructor(private val dao: FoodDao) : FoodRepository {

    private val mutex = Mutex()
    private var searchable: List<SearchableFood>? = null

    override suspend fun search(query: String): List<SearchableFood> = withContext(Dispatchers.Default) {
        searchFoods(allFoods(), query)
    }

    /** About 5,300 short rows, so they're read once and kept in memory. */
    private suspend fun allFoods(): List<SearchableFood> = mutex.withLock {
        searchable ?: dao.allFoods()
            .map { SearchableFood("$USDA_PREFIX${it.id}", it.name, it.calories, it.aliases) }
            .also { searchable = it }
    }

    override suspend fun more(keys: Collection<String>): Map<String, Map<Nutrient, Double>> =
        keys.mapNotNull { key -> key.takeIf { it.startsWith(USDA_PREFIX) }?.removePrefix(USDA_PREFIX)?.toIntOrNull() }
            .distinct()
            // SQLite takes at most 999 values at once.
            .chunked(500)
            .flatMap { dao.more(it) }
            .associate { "$USDA_PREFIX${it.foodId}" to it.toMap() }

    override suspend fun find(key: String): Food? {
        val id = key.removePrefix(USDA_PREFIX).toIntOrNull() ?: return null
        val row = dao.food(id) ?: return null
        val per100g = Nutrients(row.calories, row.protein, row.carbs, row.fat, more(listOf(key))[key].orEmpty())
        return Food(
            key = key,
            name = row.name,
            per100g = per100g,
            portions = dao.portions(id).map { Portion(it.label, it.grams, per100g * (it.grams / 100)) },
        )
    }
}
