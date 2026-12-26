package com.rohitlko.swasthly.ui.habits

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.habits.HabitColor
import com.rohitlko.swasthly.data.habits.HabitIcon

// The icons are Google's Material Symbols (Apache License 2.0).

@get:DrawableRes
internal val HabitIcon.drawable: Int
    get() = when (this) {
        HabitIcon.Check -> R.drawable.ic_habit_check
        HabitIcon.Star -> R.drawable.ic_habit_star
        HabitIcon.Heart -> R.drawable.ic_habit_heart
        HabitIcon.Gym -> R.drawable.ic_habit_gym
        HabitIcon.Run -> R.drawable.ic_habit_run
        HabitIcon.Walk -> R.drawable.ic_habit_walk
        HabitIcon.Bike -> R.drawable.ic_habit_bike
        HabitIcon.Swim -> R.drawable.ic_habit_swim
        HabitIcon.Meditate -> R.drawable.ic_habit_meditate
        HabitIcon.Read -> R.drawable.ic_habit_read
        HabitIcon.Write -> R.drawable.ic_habit_write
        HabitIcon.Study -> R.drawable.ic_habit_study
        HabitIcon.Music -> R.drawable.ic_habit_music
        HabitIcon.Art -> R.drawable.ic_habit_art
        HabitIcon.Water -> R.drawable.ic_habit_water
        HabitIcon.Meal -> R.drawable.ic_habit_meal
        HabitIcon.Fruit -> R.drawable.ic_habit_fruit
        HabitIcon.Medicine -> R.drawable.ic_habit_medicine
        HabitIcon.Sleep -> R.drawable.ic_habit_sleep
        HabitIcon.Alarm -> R.drawable.ic_habit_alarm
        HabitIcon.Teeth -> R.drawable.ic_habit_teeth
        HabitIcon.Shower -> R.drawable.ic_habit_shower
        HabitIcon.Clean -> R.drawable.ic_habit_clean
        HabitIcon.Money -> R.drawable.ic_habit_money
        HabitIcon.People -> R.drawable.ic_habit_people
        HabitIcon.Pet -> R.drawable.ic_habit_pet
        HabitIcon.Plant -> R.drawable.ic_habit_plant
        HabitIcon.Outside -> R.drawable.ic_habit_outside
        HabitIcon.Game -> R.drawable.ic_habit_game
        HabitIcon.Time -> R.drawable.ic_habit_time
        HabitIcon.NoSmoking -> R.drawable.ic_habit_no_smoking
        HabitIcon.NoPhone -> R.drawable.ic_habit_no_phone
        HabitIcon.NoAlcohol -> R.drawable.ic_habit_no_alcohol
        HabitIcon.NoSnacks -> R.drawable.ic_habit_no_snacks
        HabitIcon.Coffee -> R.drawable.ic_habit_coffee
        HabitIcon.Sweets -> R.drawable.ic_habit_sweets
    }

/** For screen readers. */
@get:StringRes
internal val HabitIcon.label: Int
    get() = when (this) {
        HabitIcon.Check -> R.string.habit_icon_check
        HabitIcon.Star -> R.string.habit_icon_star
        HabitIcon.Heart -> R.string.habit_icon_heart
        HabitIcon.Gym -> R.string.habit_icon_gym
        HabitIcon.Run -> R.string.habit_icon_run
        HabitIcon.Walk -> R.string.habit_icon_walk
        HabitIcon.Bike -> R.string.habit_icon_bike
        HabitIcon.Swim -> R.string.habit_icon_swim
        HabitIcon.Meditate -> R.string.habit_icon_meditate
        HabitIcon.Read -> R.string.habit_icon_read
        HabitIcon.Write -> R.string.habit_icon_write
        HabitIcon.Study -> R.string.habit_icon_study
        HabitIcon.Music -> R.string.habit_icon_music
        HabitIcon.Art -> R.string.habit_icon_art
        HabitIcon.Water -> R.string.habit_icon_water
        HabitIcon.Meal -> R.string.habit_icon_meal
        HabitIcon.Fruit -> R.string.habit_icon_fruit
        HabitIcon.Medicine -> R.string.habit_icon_medicine
        HabitIcon.Sleep -> R.string.habit_icon_sleep
        HabitIcon.Alarm -> R.string.habit_icon_alarm
        HabitIcon.Teeth -> R.string.habit_icon_teeth
        HabitIcon.Shower -> R.string.habit_icon_shower
        HabitIcon.Clean -> R.string.habit_icon_clean
        HabitIcon.Money -> R.string.habit_icon_money
        HabitIcon.People -> R.string.habit_icon_people
        HabitIcon.Pet -> R.string.habit_icon_pet
        HabitIcon.Plant -> R.string.habit_icon_plant
        HabitIcon.Outside -> R.string.habit_icon_outside
        HabitIcon.Game -> R.string.habit_icon_game
        HabitIcon.Time -> R.string.habit_icon_time
        HabitIcon.NoSmoking -> R.string.habit_icon_no_smoking
        HabitIcon.NoPhone -> R.string.habit_icon_no_phone
        HabitIcon.NoAlcohol -> R.string.habit_icon_no_alcohol
        HabitIcon.NoSnacks -> R.string.habit_icon_no_snacks
        HabitIcon.Coffee -> R.string.habit_icon_coffee
        HabitIcon.Sweets -> R.string.habit_icon_sweets
    }

@get:StringRes
internal val HabitColor.label: Int
    get() = when (this) {
        HabitColor.Teal -> R.string.habit_color_teal
        HabitColor.Green -> R.string.habit_color_green
        HabitColor.Lime -> R.string.habit_color_lime
        HabitColor.Yellow -> R.string.habit_color_yellow
        HabitColor.Orange -> R.string.habit_color_orange
        HabitColor.Red -> R.string.habit_color_red
        HabitColor.Pink -> R.string.habit_color_pink
        HabitColor.Purple -> R.string.habit_color_purple
        HabitColor.Indigo -> R.string.habit_color_indigo
        HabitColor.Blue -> R.string.habit_color_blue
        HabitColor.Brown -> R.string.habit_color_brown
        HabitColor.Gray -> R.string.habit_color_gray
    }

private class Shades(val light: Color, val dark: Color, val onDark: Color)

/** Null is the app's own teal. */
private val HabitColor.shades: Shades?
    get() = when (this) {
        HabitColor.Teal -> null
        HabitColor.Green -> Shades(Color(0xFF15803D), Color(0xFF86EFAC), Color(0xFF052E16))
        HabitColor.Lime -> Shades(Color(0xFF4D7C0F), Color(0xFFBEF264), Color(0xFF1A2E05))
        HabitColor.Yellow -> Shades(Color(0xFFA16207), Color(0xFFFDE047), Color(0xFF422006))
        HabitColor.Orange -> Shades(Color(0xFFC2410C), Color(0xFFFDBA74), Color(0xFF431407))
        HabitColor.Red -> Shades(Color(0xFFB91C1C), Color(0xFFFCA5A5), Color(0xFF450A0A))
        HabitColor.Pink -> Shades(Color(0xFFBE185D), Color(0xFFF9A8D4), Color(0xFF500724))
        HabitColor.Purple -> Shades(Color(0xFF7E22CE), Color(0xFFD8B4FE), Color(0xFF3B0764))
        HabitColor.Indigo -> Shades(Color(0xFF4338CA), Color(0xFFA5B4FC), Color(0xFF1E1B4B))
        HabitColor.Blue -> Shades(Color(0xFF1D4ED8), Color(0xFF93C5FD), Color(0xFF172554))
        HabitColor.Brown -> Shades(Color(0xFF6D4C41), Color(0xFFD7B8A8), Color(0xFF2E1A12))
        HabitColor.Gray -> Shades(Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF0F172A))
    }

/** The colour itself, to choose from. */
internal fun HabitColor.main(scheme: ColorScheme): Color {
    val shades = shades ?: return scheme.primary
    return if (scheme.isDark) shades.dark else shades.light
}

private val ColorScheme.isDark: Boolean get() = surface.luminance() < 0.5f

/** The app's colours with this habit's colour in place of teal. */
internal fun ColorScheme.of(habit: HabitColor): ColorScheme {
    val shades = habit.shades ?: return this
    val main = habit.main(this)
    val container = main.copy(alpha = if (isDark) 0.24f else 0.18f).compositeOver(surface)
    val onContainer = lerp(main, onSurface, 0.45f)
    return copy(
        primary = main,
        onPrimary = if (isDark) shades.onDark else Color.White,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        surfaceContainer = main.copy(alpha = 0.06f).compositeOver(surfaceContainer),
    )
}

/** The app's own colours, also inside a [HabitTheme]. */
internal val LocalAppColors = compositionLocalOf<ColorScheme> { error("Only inside a HabitTheme") }

/** Everything inside gets the habit's colour, and changes smoothly to another one. */
@Composable
internal fun HabitTheme(color: HabitColor, content: @Composable () -> Unit) {
    val app = MaterialTheme.colorScheme
    val scheme = app.of(color)
    val primary by animateColorAsState(scheme.primary, label = "primary")
    val onPrimary by animateColorAsState(scheme.onPrimary, label = "onPrimary")
    val container by animateColorAsState(scheme.primaryContainer, label = "container")
    val onContainer by animateColorAsState(scheme.onPrimaryContainer, label = "onContainer")
    val second by animateColorAsState(scheme.secondaryContainer, label = "second")
    val onSecond by animateColorAsState(scheme.onSecondaryContainer, label = "onSecond")
    val card by animateColorAsState(scheme.surfaceContainer, label = "card")
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondaryContainer = second,
            onSecondaryContainer = onSecond,
            surfaceContainer = card,
        ),
    ) {
        CompositionLocalProvider(LocalAppColors provides app, content = content)
    }
}
