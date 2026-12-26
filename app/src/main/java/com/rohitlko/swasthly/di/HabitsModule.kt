package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.habits.FirestoreHabitsRepository
import com.rohitlko.swasthly.data.habits.HabitsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface HabitsModule {
    @Binds
    fun bindHabitsRepository(impl: FirestoreHabitsRepository): HabitsRepository
}
