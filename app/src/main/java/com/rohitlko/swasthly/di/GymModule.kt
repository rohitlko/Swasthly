package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.gym.BuiltInExerciseLibrary
import com.rohitlko.swasthly.data.gym.ExerciseLibrary
import com.rohitlko.swasthly.data.gym.FirestoreGymRepository
import com.rohitlko.swasthly.data.gym.GymRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class GymModule {

    @Binds
    abstract fun bindGymRepository(impl: FirestoreGymRepository): GymRepository

    @Binds
    abstract fun bindExerciseLibrary(impl: BuiltInExerciseLibrary): ExerciseLibrary
}
