/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.ThemeColor
import com.pandulapeter.campfire.data.model.preferences.takesAccent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ThemeAccentTest {

    private val palettes = mapOf(
        ThemeColor.RED to MaterialColorSchemes.Red,
        ThemeColor.ORANGE to OrangeColorScheme,
        ThemeColor.YELLOW to MaterialColorSchemes.Yellow,
        ThemeColor.GREEN to MaterialColorSchemes.Green,
        ThemeColor.TEAL to MaterialColorSchemes.Teal,
        ThemeColor.BLUE to MaterialColorSchemes.Blue,
        ThemeColor.PURPLE to MaterialColorSchemes.Purple,
        ThemeColor.PINK to MaterialColorSchemes.Pink,
        ThemeColor.GRAY to GrayColorScheme,
    )

    @Test
    fun `every color that takes an accent is one`() = ThemeColor.entries.forEach { color ->
        assertEquals(color.takesAccent, color.accent != null, color.id)
        assertEquals(color.takesAccent, color in palettes, color.id)
    }

    @Test
    fun `every accent is legible on the surfaces of every palette`() = palettes.forEach { (themeColor, palette) ->
        palettes.keys.filter { it != themeColor }.forEach { accentColor ->
            val pair = palette.withAccent(themeColor = themeColor, accentColor = accentColor)
            val accent = assertNotNull(accentColor.accent)
            assertEquals(accent.light to accent.dark, pair.lightSecondAccent to pair.darkSecondAccent)
            (pair.light.surfaces().map { pair.lightSecondAccent to it } + pair.dark.surfaces().map { pair.darkSecondAccent to it }).forEach { (color, surface) ->
                assertTrue(contrast(color, surface) >= 4.5f, "${accentColor.id} on ${themeColor.id}: ${contrast(color, surface)}")
            }
        }
    }

    @Test
    fun `every accent still stands out on what lights a chord as it is played or found`() = (palettes + (ThemeColor.CAMPFIRE to CampfireColorScheme)).forEach { (themeColor, palette) ->
        (listOf(null) + palettes.keys).forEach { accentColor ->
            val pair = palette.withAccent(themeColor = themeColor, accentColor = accentColor)
            listOf(pair.lightSecondAccent to pair.light.secondaryContainer, pair.darkSecondAccent to pair.dark.secondaryContainer).forEach { (color, surface) ->
                assertTrue(contrast(color, surface) >= 3f, "${accentColor?.id} on ${themeColor.id}: ${contrast(color, surface)}")
            }
        }
    }

    @Test
    fun `every accent is legible on the audience’s light page and on its dark one`() = (palettes + (ThemeColor.CAMPFIRE to CampfireColorScheme)).forEach { (themeColor, palette) ->
        (palettes.keys + null).forEach { accentColor ->
            val pair = palette.withAccent(themeColor = themeColor, accentColor = accentColor)
            assertTrue(contrast(pair.lightSecondAccent, Color.White) >= 4.5f, "${accentColor?.id} of ${themeColor.id} on white: ${contrast(pair.lightSecondAccent, Color.White)}")
            assertTrue(contrast(pair.darkSecondAccent, Color.Black) >= 4.5f, "${accentColor?.id} of ${themeColor.id} on black")
        }
    }

    @Test
    fun `a palette without an accent of the user’s is itself`() {
        assertSame(CampfireColorScheme, CampfireColorScheme.withAccent(themeColor = ThemeColor.CAMPFIRE, accentColor = ThemeColor.GREEN))
        assertSame(CampfireColorScheme, CampfireColorScheme.withAccent(themeColor = null, accentColor = ThemeColor.GREEN))
        assertSame(OrangeColorScheme, OrangeColorScheme.withAccent(themeColor = ThemeColor.SYSTEM, accentColor = ThemeColor.GREEN))
        assertSame(OrangeColorScheme, OrangeColorScheme.withAccent(themeColor = ThemeColor.ORANGE, accentColor = null))
        assertSame(OrangeColorScheme, OrangeColorScheme.withAccent(themeColor = ThemeColor.ORANGE, accentColor = ThemeColor.ORANGE))
    }

    /** What a chord, a key, or a section title rests on. */
    private fun ColorScheme.surfaces() = listOf(background, surface, surfaceContainerLowest, surfaceContainerLow, surfaceContainer, surfaceContainerHigh)

    private fun contrast(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
