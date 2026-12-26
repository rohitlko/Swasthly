package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.account.AccountData
import com.rohitlko.swasthly.data.account.AppScope
import com.rohitlko.swasthly.data.account.FirestoreAccountData
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AccountModule {

    @Binds
    abstract fun bindAccountData(impl: FirestoreAccountData): AccountData

    companion object {
        @Provides
        @Singleton
        @AppScope
        fun provideAppScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
