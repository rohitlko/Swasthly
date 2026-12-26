package com.rohitlko.swasthly.reminders

import com.rohitlko.swasthly.data.food.FoodLogRepository
import com.rohitlko.swasthly.data.gym.GymRepository
import com.rohitlko.swasthly.data.habits.HabitsRepository
import com.rohitlko.swasthly.data.profile.ProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileStatus
import com.rohitlko.swasthly.data.water.WaterRepository
import com.rohitlko.swasthly.data.weight.WeightRepository
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.planFor
import com.rohitlko.swasthly.domain.suggestedWaterGoalMl
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Decides whether a reminder still makes sense at the moment it's due. */
class ReminderChecker @Inject constructor(
    private val foodLogRepository: FoodLogRepository,
    private val waterRepository: WaterRepository,
    private val gymRepository: GymRepository,
    private val habitsRepository: HabitsRepository,
    private val weightRepository: WeightRepository,
    private val profileRepository: ProfileRepository,
    private val clock: Clock,
) {
    /** If today's data can't be read, daily things are still worth a reminder, but a workout may not be planned. */
    suspend fun isNeeded(kind: ReminderKind, userId: String): Boolean {
        val today = LocalDate.now(clock)
        return when (kind) {
            ReminderKind.Weight -> weightRepository.observeRecent(userId).first().orEmpty().none { it.day == today }
            ReminderKind.Breakfast, ReminderKind.Lunch, ReminderKind.Dinner, ReminderKind.Snack ->
                foodLogRepository.observeDay(userId, today).first().orEmpty().none { it.meal == kind.meal }
            ReminderKind.Water -> needsWater(userId, today)
            ReminderKind.Workout -> hasWorkoutLeft(userId, today)
            ReminderKind.Habits -> habitsRepository.observe(userId).first().orEmpty()
                .any { today.dayOfWeek in it.weekdays && today !in it.doneDates }
        }
    }

    private suspend fun needsWater(userId: String, today: LocalDate): Boolean {
        val total = waterRepository.observeTotal(userId, today).first() ?: return true
        val goal = waterRepository.observeGoal(userId).first()
            ?: (profileRepository.observe(userId).first() as? ProfileStatus.Found)
                ?.let { suggestedWaterGoalMl(it.profile.weightKg) }
            ?: return true
        return total < goal
    }

    private suspend fun hasWorkoutLeft(userId: String, today: LocalDate): Boolean {
        val saved = gymRepository.observeDays(userId, today, today).first()?.firstOrNull()
        val schedule = gymRepository.observeSchedule(userId).first().orEmpty()
        val workouts = gymRepository.observeWorkouts(userId).first().orEmpty()
        val plan = planFor(today, today, saved, schedule, workouts) ?: return false
        return !plan.isRest && !plan.isComplete
    }
}
