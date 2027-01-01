package com.ramishi.swasthly.di

import com.ramishi.swasthly.data.weight.FirestoreWeightRepository
import com.ramishi.swasthly.data.weight.WeightRepository
import com.ramishi.swasthly.reminders.AndroidReminderAlarms
import com.ramishi.swasthly.reminders.AndroidRestAlert
import com.ramishi.swasthly.reminders.PhoneReminderStore
import com.ramishi.swasthly.reminders.ReminderAlarms
import com.ramishi.swasthly.reminders.ReminderStore
import com.ramishi.swasthly.reminders.RestAlert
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
