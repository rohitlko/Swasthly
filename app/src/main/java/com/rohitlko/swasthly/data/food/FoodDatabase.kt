package com.rohitlko.swasthly.data.food

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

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

    @Query("SELECT * FROM portion WHERE foodId = :foodId ORDER BY id")
    suspend fun portions(foodId: Int): List<PortionRow>
}

@Database(entities = [FoodRow::class, PortionRow::class], version = 1, exportSchema = false)
abstract class FoodDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
}
