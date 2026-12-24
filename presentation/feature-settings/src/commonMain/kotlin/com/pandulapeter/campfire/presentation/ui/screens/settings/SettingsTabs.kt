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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab

/**
 * The settings screen's tabs: every one but those that change nothing. The Song tab goes with the songs, the Metronome
 * tab once neither the metronome nor the backing tracks are on, as nothing then plays a click (a backing's click is set
 * up there too), the Backing tab with the backing tracks, and
 * the Audience tab with the audience screen, which not every platform can show ([isAudienceScreenSupported]).
 */
internal fun settingsTabs(
    userPreferences: UserPreferences?,
    isAudienceScreenSupported: Boolean,
) = SettingsTab.entries.filter { tab ->
    when (tab) {
        SettingsTab.SONG -> userPreferences?.areSongsEnabled != false
        SettingsTab.METRONOME -> userPreferences?.isMetronomeEnabled != false || userPreferences.areBackingTracksEnabled
        SettingsTab.BACKING -> userPreferences?.areBackingTracksEnabled != false
        SettingsTab.AUDIENCE -> isAudienceScreenSupported && userPreferences.isAudienceScreenOffered
        else -> true
    }
}
