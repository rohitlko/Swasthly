package com.ramishi.swasthly.di

import com.ramishi.swasthly.data.steps.HealthConnectSteps
import com.ramishi.swasthly.data.steps.PhoneStepsStore
import com.ramishi.swasthly.data.steps.StepsSource
import com.ramishi.swasthly.data.steps.StepsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface StepsModule {
    @Binds
    fun bindStepsSource(impl: HealthConnectSteps): StepsSource

    @Binds
    fun bindStepsStore(impl: PhoneStepsStore): StepsStore
}
