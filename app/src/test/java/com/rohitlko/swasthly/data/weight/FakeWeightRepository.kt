package com.rohitlko.swasthly.data.weight

import com.rohitlko.swasthly.domain.WeightEnds
import com.rohitlko.swasthly.domain.WeightEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class FakeWeightRepository : WeightRepository {
    val entries = MutableStateFlow<List<WeightEntry>?>(emptyList())
    val profileWeights = mutableListOf<Double>()
    var accepts = true

    override fun observeRecent(userId: String) = entries

    override fun observeEnds(userId: String) = entries.map { all ->
        all?.sortedBy { it.day }?.takeIf { it.isNotEmpty() }?.let { WeightEnds(it.first(), it.last()) }
    }

    override fun observeDays(userId: String, from: LocalDate, to: LocalDate) =
        entries.map { all -> all?.filter { it.day in from..to }?.sortedBy { it.day } }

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
