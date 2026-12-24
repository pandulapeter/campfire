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
        assertEquals(SettingsTab.entries, settingsTabs(userPreferences = testPreferences(), isAudienceScreenSupported = true))

    @Test
    fun `the song and the audience tabs go with the songs and the metronome tab with both the metronome and the backing tracks`() = assertEquals(
        SettingsTab.entries - SettingsTab.SONG - SettingsTab.METRONOME - SettingsTab.BACKING - SettingsTab.AUDIENCE,
        settingsTabs(userPreferences = testPreferences().copy(areSongsEnabled = false, isMetronomeEnabled = false, areBackingTracksEnabled = false), isAudienceScreenSupported = true),
    )

    @Test
    fun `the metronome tab stays while the backing tracks are on - their click playing in it`() = assertEquals(
        SettingsTab.entries,
        settingsTabs(userPreferences = testPreferences().copy(isMetronomeEnabled = false), isAudienceScreenSupported = true),
    )

    @Test
    fun `the backing tab goes with the backing tracks - the metronome tab staying with the metronome`() = assertEquals(
        SettingsTab.entries - SettingsTab.BACKING,
        settingsTabs(userPreferences = testPreferences().copy(areBackingTracksEnabled = false), isAudienceScreenSupported = true),
    )

    @Test
    fun `the audience tab goes with the audience screen and is missing where there can be none`() {
        val expected = SettingsTab.entries - SettingsTab.AUDIENCE
        assertEquals(expected, settingsTabs(userPreferences = testPreferences().copy(isAudienceScreenEnabled = false), isAudienceScreenSupported = true))
        assertEquals(expected, settingsTabs(userPreferences = testPreferences(), isAudienceScreenSupported = false))
    }
}
