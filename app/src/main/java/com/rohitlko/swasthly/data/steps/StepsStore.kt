package com.rohitlko.swasthly.data.steps

import android.content.Context
import androidx.core.content.edit
import com.rohitlko.swasthly.domain.USUAL_STEP_GOAL
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject

data class StepsSettings(
    /** The day the user connected steps. Null means not connected, also if Health Connect would allow it. */
    val connectedOn: LocalDate? = null,
    /** "Not now", or steps were turned off: Home doesn't show them. */
    val isHidden: Boolean = false,
    val goal: Int = USUAL_STEP_GOAL,
    /** The last day with confetti, which falls once a day at most. */
    val celebratedOn: LocalDate? = null,
)

/** Kept on this phone only, for one account. */
interface StepsStore {
    /** Not connected if another account, or nobody, set it up here. */
    fun load(userId: String): StepsSettings
    fun save(userId: String, settings: StepsSettings)
    fun clear()
}

private const val USER = "userId"
private const val CONNECTED_ON = "connectedOn"
private const val HIDDEN = "hidden"
private const val GOAL = "goal"
private const val CELEBRATED_ON = "celebratedOn"
private const val NEVER = Long.MIN_VALUE

class PhoneStepsStore @Inject constructor(@ApplicationContext context: Context) : StepsStore {

    private val preferences = context.getSharedPreferences("steps", Context.MODE_PRIVATE)

    override fun load(userId: String): StepsSettings {
        if (preferences.getString(USER, null) != userId) return StepsSettings()
        return StepsSettings(
            connectedOn = day(CONNECTED_ON),
            isHidden = preferences.getBoolean(HIDDEN, false),
            goal = preferences.getInt(GOAL, USUAL_STEP_GOAL),
            celebratedOn = day(CELEBRATED_ON),
        )
    }

    override fun save(userId: String, settings: StepsSettings) = preferences.edit {
        putString(USER, userId)
        putLong(CONNECTED_ON, settings.connectedOn?.toEpochDay() ?: NEVER)
        putBoolean(HIDDEN, settings.isHidden)
        putInt(GOAL, settings.goal)
        putLong(CELEBRATED_ON, settings.celebratedOn?.toEpochDay() ?: NEVER)
    }

    override fun clear() = preferences.edit { clear() }

    private fun day(key: String) = preferences.getLong(key, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
}
