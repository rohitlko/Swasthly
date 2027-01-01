package com.ramishi.swasthly.di

import com.ramishi.swasthly.data.water.FirestoreWaterRepository
import com.ramishi.swasthly.data.water.WaterRepository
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
