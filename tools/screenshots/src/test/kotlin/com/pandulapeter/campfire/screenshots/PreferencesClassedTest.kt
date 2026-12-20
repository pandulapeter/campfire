/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.mainScreensSettings
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songDetailsSettings
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PreferencesClassedTest {

    @Test
    fun `every preference is varied in a screen's combinations or says why it needs none`() {
        val preferences = UserPreferences::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.map { it.name }.toSet()
        val varied = (songDetailsSettings + mainScreensSettings).flatMap { it.preferences }.toSet()
        assertEquals(emptySet(), preferences - varied - unvariedPreferences.keys, "Add these to a screen's settings, or to unvariedPreferences with the reason.")
        assertEquals(emptySet(), varied intersect unvariedPreferences.keys, "These are varied, whatever unvariedPreferences says.")
    }
}
