package com.rohitlko.swasthly

import android.app.Application
import com.rohitlko.swasthly.reminders.Reminders
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SwasthlyApplication : Application() {

    @Inject lateinit var reminders: Reminders

    override fun onCreate() {
        super.onCreate()
        // "Force stop" removes alarms, so they are set again whenever the app starts.
        reminders.scheduleAll()
    }
}
