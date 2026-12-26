package com.rohitlko.swasthly.data.food

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.rohitlko.swasthly.domain.Nutrient

// The file is built by tools/build_foods.py. Keep the tables there and here the same.

/** The numbers are per 100 g. */
@Entity(tableName = "food")
data class FoodRow(
    @PrimaryKey val id: Int,
    val name: String,
    /** Other words that should find this food, such as "aloo" for potato. */
    val aliases: String,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

/** Per 100 g too, and null if USDA has no value. A table of its own, so searching doesn't have to read it. */
@Entity(tableName = "more")
data class MoreRow(
    @PrimaryKey val foodId: Int,
    val fibre: Double?,
    val potassium: Double?,
    val calcium: Double?,
    val iron: Double?,
    val magnesium: Double?,
    val zinc: Double?,
    val vitaminA: Double?,
    val vitaminC: Double?,
    val vitaminD: Double?,
    val vitaminB12: Double?,
    val vitaminK: Double?,
    val folate: Double?,
    val sugar: Double?,
    val saturatedFat: Double?,
    val salt: Double?,
) {
    fun toMap(): Map<Nutrient, Double> = buildMap {
        fibre?.let { put(Nutrient.Fibre, it) }
        potassium?.let { put(Nutrient.Potassium, it) }
        calcium?.let { put(Nutrient.Calcium, it) }
        iron?.let { put(Nutrient.Iron, it) }
        magnesium?.let { put(Nutrient.Magnesium, it) }
        zinc?.let { put(Nutrient.Zinc, it) }
        vitaminA?.let { put(Nutrient.VitaminA, it) }
        vitaminC?.let { put(Nutrient.VitaminC, it) }
        vitaminD?.let { put(Nutrient.VitaminD, it) }
        vitaminB12?.let { put(Nutrient.VitaminB12, it) }
        vitaminK?.let { put(Nutrient.VitaminK, it) }
        folate?.let { put(Nutrient.Folate, it) }
        sugar?.let { put(Nutrient.Sugar, it) }
        saturatedFat?.let { put(Nutrient.SaturatedFat, it) }
        salt?.let { put(Nutrient.Salt, it) }
    }
}

@Entity(tableName = "portion", indices = [Index("foodId")])
data class PortionRow(
    @PrimaryKey val id: Int,
    val foodId: Int,
    val label: String,
    val grams: Double,
)

@Dao
interface FoodDao {
    @Query("SELECT * FROM food")
    suspend fun allFoods(): List<FoodRow>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun food(id: Int): FoodRow?

    @Query("SELECT * FROM more WHERE foodId IN (:ids)")
    suspend fun more(ids: List<Int>): List<MoreRow>

    @Query("SELECT * FROM portion WHERE foodId = :foodId ORDER BY id")
    suspend fun portions(foodId: Int): List<PortionRow>
}

@Database(entities = [FoodRow::class, MoreRow::class, PortionRow::class], version = 4, exportSchema = false)
abstract class FoodDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
}
