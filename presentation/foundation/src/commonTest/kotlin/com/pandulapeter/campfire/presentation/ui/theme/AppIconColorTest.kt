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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.ThemeColor
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class AppIconColorTest {

    @Test
    fun `the icon takes every theme color while it is themed and keeps the app’s own while it is not`() = ThemeColor.entries.forEach { color ->
        assertEquals(color, testPreferences().copy(themeColor = color, isAppIconThemed = true).appIconThemeColor)
        assertEquals(ThemeColor.CAMPFIRE, testPreferences().copy(themeColor = color, isAppIconThemed = false).appIconThemeColor)
    }

    @Test
    fun `preferences not read yet ask for the app’s own icon`() {
        val unread: UserPreferences? = null
        assertEquals(ThemeColor.CAMPFIRE, unread.appIconThemeColor)
    }

    @Test
    fun `only the System color has no icon file of its own`() = ThemeColor.entries.forEach { color ->
        assertEquals(if (color == ThemeColor.SYSTEM) ThemeColor.CAMPFIRE else color, color.appIconColor)
    }
}
