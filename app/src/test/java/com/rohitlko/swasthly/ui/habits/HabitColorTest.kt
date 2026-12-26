package com.rohitlko.swasthly.ui.habits

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.rohitlko.swasthly.data.habits.HabitColor
import com.rohitlko.swasthly.ui.theme.DarkColors
import com.rohitlko.swasthly.ui.theme.LightColors
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitColorTest {

    private fun contrast(one: Color, other: Color): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `every colour is easy to read in light and dark mode`() {
        for (app in listOf(LightColors, DarkColors)) for (color in HabitColor.entries) {
            val scheme = app.of(color)
            fun check(what: String, one: Color, other: Color, atLeast: Double) = contrast(one, other).let {
                assertTrue("$color $what in ${if (app == DarkColors) "dark" else "light"}: $it", it >= atLeast)
            }
            check("number on a done day", scheme.onPrimary, scheme.primary, 4.5)
            check("text button on the page", scheme.primary, scheme.surface, 4.5)
            check("ring on a card", scheme.primary, scheme.surfaceContainer, 3.0)
            check("icon on its tile", scheme.primary, scheme.primaryContainer, 3.0)
            check("text on a label", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
            check("grey text on a card", scheme.onSurfaceVariant, scheme.surfaceContainer, 4.5)
        }
    }
}
