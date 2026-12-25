package com.rohitlko.swasthly.data.profile

import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDate

val testProfile = Profile(
    firstName = "Asha",
    birthDate = LocalDate.of(1990, 5, 31),
    sex = Sex.Female,
    heightCm = 165.0,
    weightKg = 70.0,
    activityLevel = ActivityLevel.Light,
    goal = Goal.Lose,
    targetWeightKg = 62.0,
    weeklyPaceKg = 0.5,
    units = Units.Metric,
)

class FakeProfileRepository : ProfileRepository {
    val status = MutableSharedFlow<ProfileStatus>(replay = 1)
    val observedUsers = mutableListOf<String>()
    val saved = mutableListOf<Pair<String, Profile>>()
    var acceptsSaves = true

    override fun observe(userId: String) = status.also { observedUsers += userId }

    override suspend fun save(userId: String, profile: Profile): Boolean {
        saved += userId to profile
        return acceptsSaves
    }
}
