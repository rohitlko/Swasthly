package com.rohitlko.swasthly.data.weight

import com.rohitlko.swasthly.domain.WeightEntry
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

class FakeWeightRepository : WeightRepository {
    val entries = MutableStateFlow<List<WeightEntry>?>(emptyList())
    val profileWeights = mutableListOf<Double>()
    var accepts = true

    override fun observeRecent(userId: String) = entries

    override suspend fun save(userId: String, entry: WeightEntry, updatesProfile: Boolean): Boolean {
        if (accepts) {
            entries.value = (entries.value.orEmpty().filter { it.day != entry.day } + entry).sortedByDescending { it.day }
            if (updatesProfile) profileWeights += entry.weightKg
        }
        return accepts
    }

    override suspend fun delete(userId: String, day: LocalDate): Boolean {
        if (accepts) entries.value = entries.value?.filter { it.day != day }
        return accepts
    }
}
