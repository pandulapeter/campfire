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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory

/**
 * The settings screen's categories: every one but those that change nothing. Song goes with the songs, Metronome
 * once neither the metronome nor the backing tracks are on, as nothing then plays a click (a backing's click is set
 * up there too), Backing with the backing tracks, and
 * Audience with the audience screen, which not every platform can show ([isAudienceScreenSupported]), and MIDI where the
 * platform can send it ([isMidiSupported]).
 */
internal fun settingsCategories(
    userPreferences: UserPreferences?,
    isAudienceScreenSupported: Boolean,
    isMidiSupported: Boolean,
) = SettingsCategory.entries.filter { category ->
    when (category) {
        SettingsCategory.SONG -> userPreferences?.areSongsEnabled != false
        SettingsCategory.METRONOME -> userPreferences?.isMetronomeEnabled != false || userPreferences.areBackingTracksEnabled
        SettingsCategory.BACKING -> userPreferences?.areBackingTracksEnabled != false
        SettingsCategory.AUDIENCE -> isAudienceScreenSupported && userPreferences.isAudienceScreenOffered
        SettingsCategory.MIDI -> isMidiSupported
        else -> true
    }
}
