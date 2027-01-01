package com.ramishi.swasthly.di

import android.content.Context
import androidx.room.Room
import com.ramishi.swasthly.data.food.BuiltInFoodRepository
import com.ramishi.swasthly.data.food.FirestoreFoodLogRepository
import com.ramishi.swasthly.data.food.FirestoreMyFoodRepository
import com.ramishi.swasthly.data.food.FirestoreMyProductsRepository
import com.ramishi.swasthly.data.food.FoodDao
import com.ramishi.swasthly.data.food.FoodDatabase
import com.ramishi.swasthly.data.food.FoodLogRepository
import com.ramishi.swasthly.data.food.FoodRepository
import com.ramishi.swasthly.data.food.MyFoodRepository
import com.ramishi.swasthly.data.food.MyProductsRepository
import com.ramishi.swasthly.data.food.OpenFoodFacts
import com.ramishi.swasthly.data.food.ProductDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FoodModule {

    @Binds
    abstract fun bindFoodRepository(impl: BuiltInFoodRepository): FoodRepository

    @Binds
    abstract fun bindFoodLogRepository(impl: FirestoreFoodLogRepository): FoodLogRepository

    @Binds
    abstract fun bindMyFoodRepository(impl: FirestoreMyFoodRepository): MyFoodRepository

    @Binds
    abstract fun bindProductDatabase(impl: OpenFoodFacts): ProductDatabase

    @Binds
    abstract fun bindMyProductsRepository(impl: FirestoreMyProductsRepository): MyProductsRepository

    companion object {
        /**
         * Copied from the app's own files the first time it's opened. It holds no user data, so a
         * newer food list can simply replace it: raise the version in FoodDatabase.
         */
        @Provides
        @Singleton
        fun provideFoodDao(@ApplicationContext context: Context): FoodDao =
            Room.databaseBuilder(context, FoodDatabase::class.java, "foods.db")
                .createFromAsset("foods.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .foodDao()
    }
}
