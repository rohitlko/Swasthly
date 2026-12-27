package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.account.AccountData
import com.rohitlko.swasthly.data.account.AndroidUserFiles
import com.rohitlko.swasthly.data.account.AppScope
import com.rohitlko.swasthly.data.account.FirestoreAccountData
import com.rohitlko.swasthly.data.account.UserFiles
import com.rohitlko.swasthly.data.settings.AppearanceSettings
import com.rohitlko.swasthly.data.settings.CrashReports
import com.rohitlko.swasthly.data.settings.FirebaseCrashReports
import com.rohitlko.swasthly.data.settings.PhoneAppearanceSettings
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

    @Binds
    abstract fun bindUserFiles(impl: AndroidUserFiles): UserFiles

    @Binds
    abstract fun bindCrashReports(impl: FirebaseCrashReports): CrashReports

    @Binds
    abstract fun bindAppearanceSettings(impl: PhoneAppearanceSettings): AppearanceSettings

    companion object {
        @Provides
        @Singleton
        @AppScope
        fun provideAppScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
