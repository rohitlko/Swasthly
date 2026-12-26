package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.settings.CalorieSettingsRepository
import com.rohitlko.swasthly.data.settings.FirestoreCalorieSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SettingsModule {
    @Binds
    fun bindCalorieSettingsRepository(impl: FirestoreCalorieSettingsRepository): CalorieSettingsRepository
}
