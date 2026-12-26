package com.rohitlko.swasthly.di

import com.rohitlko.swasthly.data.weight.FirestoreWeightRepository
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.reminders.AndroidReminderAlarms
import com.rohitlko.swasthly.reminders.AndroidRestAlert
import com.rohitlko.swasthly.reminders.PhoneReminderStore
import com.rohitlko.swasthly.reminders.ReminderAlarms
import com.rohitlko.swasthly.reminders.ReminderStore
import com.rohitlko.swasthly.reminders.RestAlert
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface RemindersModule {
    @Binds
    fun bindReminderStore(impl: PhoneReminderStore): ReminderStore

    @Binds
    fun bindReminderAlarms(impl: AndroidReminderAlarms): ReminderAlarms

    @Binds
    fun bindRestAlert(impl: AndroidRestAlert): RestAlert

    @Binds
    fun bindWeightRepository(impl: FirestoreWeightRepository): WeightRepository
}
