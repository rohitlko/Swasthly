package com.rohitlko.swasthly.data.steps

import java.time.LocalDate

enum class StepsAvailability {
    /** This phone can't have Health Connect. */
    Impossible,

    /** Health Connect, or a newer version of it, can be installed. */
    CanBeInstalled,
    Installed,
}

/** Steps counted by the phone, a watch or another app. They are only read, never saved by this app. */
interface StepsSource {
    val availability: StepsAvailability

    /** True if the phone counts by itself once an app may read steps, so no other app is needed. */
    val phoneCounts: Boolean

    /** Null if it couldn't be found out. */
    suspend fun isAllowed(): Boolean?

    /** Days without any steps are left out. Null if they couldn't be read. */
    suspend fun read(first: LocalDate, last: LocalDate): Map<LocalDate, Int>?
}
