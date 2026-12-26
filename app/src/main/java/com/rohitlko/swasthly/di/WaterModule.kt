package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.water.FirestoreWaterRepository
import com.rohitlko.swasthly.data.water.WaterRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface WaterModule {
    @Binds
    fun bindWaterRepository(impl: FirestoreWaterRepository): WaterRepository
}
