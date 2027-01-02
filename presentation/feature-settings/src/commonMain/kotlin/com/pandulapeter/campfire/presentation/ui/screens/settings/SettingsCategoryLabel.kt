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

import com.pandulapeter.campfire.presentation.resources.midi
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.preferences_page_audience
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory

/** What a category of the settings screen is called. */
@Composable
internal fun SettingsCategory.label() = stringResource(
    when (this) {
        SettingsCategory.GENERAL -> Res.string.settings_general
        SettingsCategory.SONG -> Res.string.preferences_page_song
        SettingsCategory.CHORDS -> Res.string.chords
        SettingsCategory.METRONOME -> Res.string.metronome
        SettingsCategory.BACKING -> Res.string.backing
        SettingsCategory.AUDIENCE -> Res.string.preferences_page_audience
        SettingsCategory.FEATURES -> Res.string.settings_features
        SettingsCategory.SYNC -> Res.string.settings_group_sync
        SettingsCategory.MIDI -> Res.string.midi
        SettingsCategory.LIBRARY -> Res.string.settings_library
        SettingsCategory.ABOUT -> Res.string.settings_about
    }
)
