/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTabsTest {

    @Test
    fun `every feature on has every tab - general first`() =
        assertEquals(SettingsTab.entries, settingsTabs(userPreferences = testPreferences()))

    @Test
    fun `the song tab goes with the songs and the playback tab with both the metronome and the backing tracks`() = assertEquals(
        SettingsTab.entries - SettingsTab.SONG - SettingsTab.PLAYBACK,
        settingsTabs(userPreferences = testPreferences().copy(areSongsEnabled = false, isMetronomeEnabled = false, areBackingTracksEnabled = false)),
    )

    @Test
    fun `the playback tab stays while either the metronome or the backing tracks are on`() {
        listOf(
            testPreferences().copy(isMetronomeEnabled = false),
            testPreferences().copy(areBackingTracksEnabled = false),
        ).forEach { preferences ->
            assertEquals(SettingsTab.entries, settingsTabs(userPreferences = preferences))
        }
    }
}
