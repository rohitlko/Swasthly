package com.rohitlko.swasthly.data.steps

import java.time.LocalDate

class FakeStepsSource(
    override var availability: StepsAvailability = StepsAvailability.Installed,
    var allowed: Boolean? = true,
) : StepsSource {
    override var phoneCounts = false

    /** Null fails. */
    var steps: Map<LocalDate, Int>? = emptyMap()
    val asked = mutableListOf<ClosedRange<LocalDate>>()

    override suspend fun isAllowed() = allowed

    override suspend fun read(first: LocalDate, last: LocalDate): Map<LocalDate, Int>? {
        asked += first..last
        return steps?.filterKeys { it in first..last }
    }
}

class FakeStepsStore : StepsStore {
    val saved = mutableMapOf<String, StepsSettings>()
    override fun load(userId: String) = saved[userId] ?: StepsSettings()
    override fun save(userId: String, settings: StepsSettings) {
        saved[userId] = settings
    }
    override fun clear() = saved.clear()
}
