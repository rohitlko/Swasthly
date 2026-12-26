package com.rohitlko.swasthly.reminders

import com.rohitlko.swasthly.TestClock
import com.rohitlko.swasthly.data.auth.AuthUser
import com.rohitlko.swasthly.data.auth.FakeAuthRepository
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.food.testDalEntry
import com.rohitlko.swasthly.data.gym.FakeGymRepository
import com.rohitlko.swasthly.data.gym.chestDay
import com.rohitlko.swasthly.data.habits.FakeHabitsRepository
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.profile.FakeProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.profile.testProfile
import com.rohitlko.swasthly.data.water.FakeWaterRepository
import com.rohitlko.swasthly.data.weight.FakeWeightRepository
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.domain.SavedDay
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val clock = TestClock(Instant.parse("2026-12-26T08:00:00Z"))
    private val auth = FakeAuthRepository(AuthUser("me", "me@example.com", isEmailVerified = true))
    private val store = FakeReminderStore()
    private val alarms = FakeReminderAlarms()
    private val reminders = Reminders(auth, store, alarms, clock)

    @Test
    fun `alarms follow the settings`() {
        reminders.save(ReminderSettings(setOf(ReminderKind.Weight, ReminderKind.Lunch)))
        assertEquals(
            mapOf(
                ReminderKind.Weight to LocalDateTime.of(2026, 12, 27, 7, 0),
                ReminderKind.Lunch to LocalDateTime.of(2026, 12, 26, 13, 30),
            ),
            alarms.set,
        )
        reminders.save(ReminderSettings(setOf(ReminderKind.Lunch)))
        assertEquals(setOf(ReminderKind.Lunch), alarms.set.keys)
    }

    @Test
    fun `a restart brings them back, and a delivered one is set for the next day`() {
        reminders.save(ReminderSettings(setOf(ReminderKind.Lunch)))
        alarms.set.clear()
        reminders.scheduleAll()
        assertEquals(LocalDateTime.of(2026, 12, 26, 13, 30), alarms.set[ReminderKind.Lunch])
        clock.now = Instant.parse("2026-12-26T13:32:00Z")
        reminders.scheduleNext(ReminderKind.Lunch)
        assertEquals(LocalDateTime.of(2026, 12, 27, 13, 30), alarms.set[ReminderKind.Lunch])
    }

    @Test
    fun `logging out removes everything, and another account starts empty`() {
        reminders.save(ReminderSettings(setOf(ReminderKind.Lunch)))
        val other = FakeAuthRepository(AuthUser("other", "other@example.com", isEmailVerified = true))
        assertEquals(ReminderSettings(), Reminders(other, store, alarms, clock).load())
        reminders.turnOff()
        assertTrue(alarms.set.isEmpty())
        assertEquals(1, alarms.hidden)
        assertEquals(ReminderSettings(), reminders.load())
    }

    private class Diary : FoodLogRepository {
        val entries = MutableStateFlow<List<FoodEntry>?>(emptyList())
        override fun observeDay(userId: String, day: LocalDate): Flow<List<FoodEntry>?> = entries
        override fun observeDays(userId: String, from: LocalDate, to: LocalDate) = error("Not used")
        override suspend fun recent(userId: String) = error("Not used")
        override suspend fun save(userId: String, entry: FoodEntry) = error("Not used")
        override suspend fun addAll(userId: String, entries: List<FoodEntry>) = error("Not used")
        override suspend fun delete(userId: String, entryId: String) = error("Not used")
    }

    private val diary = Diary()
    private val water = FakeWaterRepository()
    private val gym = FakeGymRepository()
    private val habits = FakeHabitsRepository()
    private val weights = FakeWeightRepository()
    private val profiles = FakeProfileRepository()
    private val checker = ReminderChecker(diary, water, gym, habits, weights, profiles, clock)

    private suspend fun needs(kind: ReminderKind) = checker.isNeeded(kind, "me")

    @Test
    fun `a logged meal or weight needs no reminder`() = runTest {
        assertTrue(needs(ReminderKind.Lunch))
        diary.entries.value = listOf(testDalEntry)
        assertFalse(needs(ReminderKind.Lunch))
        assertTrue(needs(ReminderKind.Dinner))
        weights.entries.value = listOf(WeightEntry(today.minusDays(1), 70.0))
        assertTrue(needs(ReminderKind.Weight))
        weights.entries.value = listOf(WeightEntry(today, 70.0))
        assertFalse(needs(ReminderKind.Weight))
    }

    @Test
    fun `water stops at the goal, suggested or chosen`() = runTest {
        profiles.status.emit(ProfileStatus.Found(testProfile))
        assertTrue(needs(ReminderKind.Water))
        water.add("me", today, suggestedWaterGoalMl(testProfile.weightKg))
        assertFalse(needs(ReminderKind.Water))
        water.setGoal("me", 5_000)
        assertTrue(needs(ReminderKind.Water))
    }

    @Test
    fun `a workout reminder needs an unfinished workout`() = runTest {
        assertFalse(needs(ReminderKind.Workout))
        fun day(isDone: Boolean) =
            SavedDay(today, chestDay.id, chestDay.name, chestDay.exercises.map { DayExercise(it, isDone) })
        gym.days.value = listOf(day(false))
        assertTrue(needs(ReminderKind.Workout))
        gym.days.value = listOf(day(true))
        assertFalse(needs(ReminderKind.Workout))
        gym.days.value = null
        assertFalse(needs(ReminderKind.Workout))
    }

    @Test
    fun `habits count only on their days and until they're done`() = runTest {
        assertFalse(needs(ReminderKind.Habits))
        fun save(day: DayOfWeek, done: Set<LocalDate>) {
            habits.habits.value = mapOf("me" to listOf(Habit("1", "Read", setOf(day), done)))
        }
        save(DayOfWeek.SATURDAY, emptySet())
        assertTrue(needs(ReminderKind.Habits))
        save(DayOfWeek.SATURDAY, setOf(today))
        assertFalse(needs(ReminderKind.Habits))
        save(DayOfWeek.MONDAY, emptySet())
        assertFalse(needs(ReminderKind.Habits))
    }
}
