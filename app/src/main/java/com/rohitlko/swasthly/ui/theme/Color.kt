package com.rohitlko.swasthly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Teal is the main colour. Coral (tertiary) is only for streaks and reached goals.
// The icon, launch screen and web pages use the same colours: res/values/colors.xml, web/public/style.css.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF00696E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB9ECEE),
    onPrimaryContainer = Color(0xFF004F53),
    secondary = Color(0xFF4A6364),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E9),
    onSecondaryContainer = Color(0xFF324B4C),
    tertiary = Color(0xFFB4432F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD2),
    onTertiaryContainer = Color(0xFF7D2A18),
    background = Color(0xFFF4FAFA),
    onBackground = Color(0xFF161D1D),
    surface = Color(0xFFF4FAFA),
    onSurface = Color(0xFF161D1D),
    surfaceVariant = Color(0xFFDAE4E5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF5F5),
    surfaceContainer = Color(0xFFE6EFEF),
    surfaceContainerHigh = Color(0xFFE0E9E9),
    surfaceContainerHighest = Color(0xFFDAE4E4),
    onSurfaceVariant = Color(0xFF3F4949),
    outline = Color(0xFF6F7979),
    outlineVariant = Color(0xFFBEC8C9),
    // Short messages at the bottom.
    inverseSurface = Color(0xFF2B3232),
    inverseOnSurface = Color(0xFFECF2F2),
    inversePrimary = Color(0xFF7FD4D8),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD4D8),
    onPrimary = Color(0xFF003739),
    primaryContainer = Color(0xFF004F53),
    onPrimaryContainer = Color(0xFFB9ECEE),
    secondary = Color(0xFFB0CCCD),
    onSecondary = Color(0xFF1B3435),
    secondaryContainer = Color(0xFF324B4C),
    onSecondaryContainer = Color(0xFFCCE8E9),
    tertiary = Color(0xFFFFB4A4),
    onTertiary = Color(0xFF5F1507),
    tertiaryContainer = Color(0xFF7D2A18),
    onTertiaryContainer = Color(0xFFFFDAD2),
    background = Color(0xFF0E1415),
    onBackground = Color(0xFFDDE4E4),
    surface = Color(0xFF0E1415),
    onSurface = Color(0xFFDDE4E4),
    surfaceVariant = Color(0xFF3F4949),
    surfaceContainerLowest = Color(0xFF090F10),
    surfaceContainerLow = Color(0xFF161D1D),
    surfaceContainer = Color(0xFF1A2122),
    surfaceContainerHigh = Color(0xFF252B2C),
    surfaceContainerHighest = Color(0xFF2F3637),
    onSurfaceVariant = Color(0xFFBEC8C9),
    outline = Color(0xFF899393),
    outlineVariant = Color(0xFF3F4949),
    inverseSurface = Color(0xFFDDE4E4),
    inverseOnSurface = Color(0xFF2B3232),
    inversePrimary = Color(0xFF00696E),
)

/** Protein, carbs and fat. Checked for colour blindness and contrast on the cards, light and dark. */
internal data class MacroColors(val protein: Color, val carbs: Color, val fat: Color)

internal val LightMacros = MacroColors(Color(0xFF0081A7), Color(0xFFB45309), Color(0xFF7C3AED))
internal val DarkMacros = MacroColors(Color(0xFF1FA3B5), Color(0xFFC98500), Color(0xFF9085E9))

/** The gradient behind the calories on Home, with white text on top. */
internal data class HeroColors(val top: Color, val bottom: Color)

internal val LightHero = HeroColors(Color(0xFF00797F), Color(0xFF004448))
internal val DarkHero = HeroColors(Color(0xFF00616A), Color(0xFF00363B))

/** The end of the ring on the gradient. */
internal val HeroMint = Color(0xFF8FF0DC)

/** A tile on Home: a soft background, and a strong colour of the same kind for its icon and name. */
internal data class TileColors(val background: Color, val content: Color)

internal data class HomeTileColors(
    val water: TileColors,
    val habits: TileColors,
    val workout: TileColors,
    val weight: TileColors,
    val steps: TileColors,
)

internal val LightTiles = HomeTileColors(
    water = TileColors(Color(0xFFD9ECFB), Color(0xFF0B5A8C)),
    habits = TileColors(Color(0xFFE9E2FB), Color(0xFF5A3BBF)),
    workout = TileColors(Color(0xFFFDEACC), Color(0xFF854500)),
    weight = TileColors(Color(0xFFD3F1E2), Color(0xFF0A6646)),
    steps = TileColors(Color(0xFFFBE0EC), Color(0xFF9C2560)),
)
internal val DarkTiles = HomeTileColors(
    water = TileColors(Color(0xFF14303F), Color(0xFF93CEF5)),
    habits = TileColors(Color(0xFF2A2444), Color(0xFFC9BAFB)),
    workout = TileColors(Color(0xFF3A2A12), Color(0xFFF7C680)),
    weight = TileColors(Color(0xFF153428), Color(0xFF8ADDB7)),
    steps = TileColors(Color(0xFF40202F), Color(0xFFF6AECB)),
)

/** Dots on the teal gradient. The names are written below them. */
internal object HeroDots {
    val water = Color(0xFF7CC4F8)
    val habits = Color(0xFFC9B5FF)
    val workout = Color(0xFFFFC266)
    val weight = Color(0xFF7FE3B3)
    val meals = Color.White
}

/** Body parts in groups, because thirteen colours couldn't be told apart. The name is always next to the colour. */
internal data class BodyColors(
    val chest: TileColors,
    val back: TileColors,
    val shoulders: TileColors,
    val arms: TileColors,
    val core: TileColors,
    val legs: TileColors,
    /** Cardio, stretching and the whole body. */
    val other: TileColors,
)

internal val LightBody = BodyColors(
    chest = LightTiles.water,
    back = LightTiles.habits,
    shoulders = LightTiles.workout,
    arms = LightTiles.steps,
    core = TileColors(Color(0xFFE9EDC9), Color(0xFF4F5D12)),
    legs = LightTiles.weight,
    other = TileColors(Color(0xFFCDEBEC), Color(0xFF00585C)),
)
internal val DarkBody = BodyColors(
    chest = DarkTiles.water,
    back = DarkTiles.habits,
    shoulders = DarkTiles.workout,
    arms = DarkTiles.steps,
    core = TileColors(Color(0xFF2C3115), Color(0xFFCCD98A)),
    legs = DarkTiles.weight,
    other = TileColors(Color(0xFF153738), Color(0xFF8CDCE0)),
)

/** The theme is dark when its background is. */
@Composable
internal fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
