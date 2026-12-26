package com.rohitlko.swasthly.data.habits

import java.time.DayOfWeek

/** What the user fills in. The security rules use the same limits. */
data class HabitDetails(
    val name: String,
    val weekdays: Set<DayOfWeek>,
    val description: String = "",
    val icon: HabitIcon = HabitIcon.Check,
    val color: HabitColor = HabitColor.Teal,
    val type: HabitType = HabitType.Build,
    /** Build: the amount to reach in a day. Quit: the most that's allowed. Null for a plain tick. */
    val target: Int? = null,
    /** What the target counts, such as "pages". Can be empty. */
    val unit: String = "",
) {
    /** Amounts are added up during the day. A limit is only ticked: did you stay within it? */
    val isCounted: Boolean get() = type == HabitType.Build && target != null
}

const val MAX_HABIT_NAME_LENGTH = 60
const val MAX_HABIT_DESCRIPTION_LENGTH = 120
const val MAX_HABIT_UNIT_LENGTH = 20
val HABIT_TARGET_RANGE = 1..10_000

/** The most that can be logged in one day. */
const val MAX_HABIT_AMOUNT = 100_000

// The names of these are saved in the database: never rename or remove one.

enum class HabitType { Build, Quit }

enum class HabitIcon {
    Check, Star, Heart, Gym, Run, Walk,
    Bike, Swim, Meditate, Read, Write, Study,
    Music, Art, Water, Meal, Fruit, Medicine,
    Sleep, Alarm, Teeth, Shower, Clean, Money,
    People, Pet, Plant, Outside, Game, Time,
    NoSmoking, NoPhone, NoAlcohol, NoSnacks, Coffee, Sweets,
}

enum class HabitColor {
    Teal, Green, Lime, Yellow, Orange, Red,
    Pink, Purple, Indigo, Blue, Brown, Gray,
}
