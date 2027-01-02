/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsCategoriesTest {

    @Test
    fun `every feature on has every category - general first`() =
        assertEquals(SettingsCategory.entries, settingsCategories(userPreferences = testPreferences(), isAudienceScreenSupported = true, isMidiSupported = true))

    @Test
    fun `the song and the audience categories go with the songs and the metronome category with both the metronome and the backing tracks`() = assertEquals(
        SettingsCategory.entries - SettingsCategory.SONG - SettingsCategory.METRONOME - SettingsCategory.BACKING - SettingsCategory.AUDIENCE,
        settingsCategories(userPreferences = testPreferences().copy(areSongsEnabled = false, isMetronomeEnabled = false, areBackingTracksEnabled = false), isAudienceScreenSupported = true, isMidiSupported = true),
    )

    @Test
    fun `the metronome category stays while the backing tracks are on - their click playing in it`() = assertEquals(
        SettingsCategory.entries,
        settingsCategories(userPreferences = testPreferences().copy(isMetronomeEnabled = false), isAudienceScreenSupported = true, isMidiSupported = true),
    )

    @Test
    fun `the backing category goes with the backing tracks - the metronome category staying with the metronome`() = assertEquals(
        SettingsCategory.entries - SettingsCategory.BACKING,
        settingsCategories(userPreferences = testPreferences().copy(areBackingTracksEnabled = false), isAudienceScreenSupported = true, isMidiSupported = true),
    )

    @Test
    fun `the audience category goes with the audience screen and is missing where there can be none`() {
        val expected = SettingsCategory.entries - SettingsCategory.AUDIENCE
        assertEquals(expected, settingsCategories(userPreferences = testPreferences().copy(isAudienceScreenEnabled = false), isAudienceScreenSupported = true, isMidiSupported = true))
        assertEquals(expected, settingsCategories(userPreferences = testPreferences(), isAudienceScreenSupported = false, isMidiSupported = true))
    }

    @Test
    fun `MIDI goes where the platform cannot send it`() =
        assertEquals(SettingsCategory.entries - SettingsCategory.MIDI, settingsCategories(userPreferences = testPreferences(), isAudienceScreenSupported = true, isMidiSupported = false))
}
