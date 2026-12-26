package com.rohitlko.swasthly.data.settings

import com.google.firebase.crashlytics.FirebaseCrashlytics
import javax.inject.Inject

/** Kept on this phone. Off until the user turns it on. */
interface CrashReports {
    val isOn: Boolean
    fun turn(on: Boolean)
}

class FirebaseCrashReports @Inject constructor() : CrashReports {

    private val crashlytics get() = FirebaseCrashlytics.getInstance()

    override val isOn get() = crashlytics.isCrashlyticsCollectionEnabled

    override fun turn(on: Boolean) {
        // Crashes from before the user agreed are never sent.
        if (on != isOn) crashlytics.deleteUnsentReports()
        crashlytics.setCrashlyticsCollectionEnabled(on)
    }
}
