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

import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.takesAccent

/** A color the second accent ([LocalSecondAccentColor]) can be drawn in, in the [light] and the [dark] half of any palette. */
class ThemeAccent internal constructor(
    val light: Color,
    val dark: Color,
)

/**
 * The second accent a theme color makes beside another one, null for the two that bring their own
 * ([takesAccent]).
 *
 * More vivid than that color's own primary, which is too muted to stand out as a chord: the hue of its seed at the tone
 * the primary has in the light half (40), and at 72 in the dark one (80 for the yellow, which is brown below that), with
 * as much chroma as the tone has room for, up to about twice the primary's. Every palette puts its surfaces at the same
 * tones, so one value reads on all of them (tested pair by pair). The orange is the app's own.
 */
val UserPreferences.ThemeColor.accent: ThemeAccent?
    get() = when (this) {
        UserPreferences.ThemeColor.CAMPFIRE,
        UserPreferences.ThemeColor.SYSTEM -> null
        UserPreferences.ThemeColor.RED -> RED
        UserPreferences.ThemeColor.ORANGE -> ORANGE
        UserPreferences.ThemeColor.YELLOW -> YELLOW
        UserPreferences.ThemeColor.GREEN -> GREEN
        UserPreferences.ThemeColor.TEAL -> TEAL
        UserPreferences.ThemeColor.BLUE -> BLUE
        UserPreferences.ThemeColor.PURPLE -> PURPLE
        UserPreferences.ThemeColor.PINK -> PINK
        UserPreferences.ThemeColor.GRAY -> GRAY
    }

/**
 * This palette of [themeColor] with [accentColor] as its second accent: itself where there is none, where the two are
 * one color, and where the palette brings its own accent.
 */
internal fun ColorSchemePair.withAccent(
    themeColor: UserPreferences.ThemeColor?,
    accentColor: UserPreferences.ThemeColor?,
): ColorSchemePair {
    val accent = accentColor?.takeIf { it != themeColor && themeColor?.takesAccent == true }?.accent ?: return this
    return copy(lightSecondAccent = accent.light, darkSecondAccent = accent.dark)
}

private val RED = ThemeAccent(light = Color(0xFFAC312E), dark = Color(0xFFFF9388))
private val ORANGE = ThemeAccent(light = CampfireColorScheme.lightSecondAccent, dark = CampfireColorScheme.darkSecondAccent)
private val YELLOW = ThemeAccent(light = Color(0xFF795904), dark = Color(0xFFFBBD04))
private val GREEN = ThemeAccent(light = Color(0xFF026E15), dark = Color(0xFF56C75B))
private val TEAL = ThemeAccent(light = Color(0xFF046B5E), dark = Color(0xFF0FC6B0))
private val BLUE = ThemeAccent(light = Color(0xFF015EB0), dark = Color(0xFF75B4FE))
private val PURPLE = ThemeAccent(light = Color(0xFF8341A3), dark = Color(0xFFDA95FE))
private val PINK = ThemeAccent(light = Color(0xFF9F347A), dark = Color(0xFFFE89D1))
private val GRAY = ThemeAccent(light = Color(0xFF5E5E5E), dark = Color(0xFFB0B0B0))
