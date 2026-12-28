package com.rohitlko.swasthly.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.rohitlko.swasthly.ui.theme.DarkBody
import com.rohitlko.swasthly.ui.theme.DarkColors
import com.rohitlko.swasthly.ui.theme.DarkHero
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightBody
import com.rohitlko.swasthly.ui.theme.LightColors
import com.rohitlko.swasthly.ui.theme.LightHero
import com.rohitlko.swasthly.ui.theme.LightTiles
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeColorTest {

    private fun check(what: String, one: Color, other: Color) {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        val contrast = (light + 0.05f) / (dark + 0.05f)
        assertTrue("$what: $contrast", contrast >= 4.5f)
    }

    @Test
    fun `names of body parts are easy to read`() {
        for (body in listOf(LightBody, DarkBody)) with(body) {
            listOf(chest, back, shoulders, arms, core, legs, other).forEach { check("$it", it.content, it.background) }
        }
    }

    @Test
    fun `text on the tiles and the gradient is easy to read`() {
        for (hero in listOf(LightHero, DarkHero)) listOf(hero.top, hero.bottom).forEach { check("$hero", Color.White, it) }
        for ((tiles, scheme) in listOf(LightTiles to LightColors, DarkTiles to DarkColors)) {
            for (tile in listOf(tiles.water, tiles.habits, tiles.workout, tiles.weight, tiles.steps)) {
                check("name on $tile", tile.content, tile.background)
                check("number on $tile", scheme.onSurface, tile.background)
                check("small text on $tile", scheme.onSurfaceVariant, tile.background)
            }
        }
    }
}
