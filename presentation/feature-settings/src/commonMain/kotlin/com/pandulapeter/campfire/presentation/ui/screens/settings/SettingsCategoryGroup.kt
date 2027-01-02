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

import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_category_group_app
import com.pandulapeter.campfire.presentation.resources.settings_category_group_playing
import com.pandulapeter.campfire.presentation.resources.settings_group_campfire
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import org.jetbrains.compose.resources.StringResource

/**
 * What the categories of the settings screen are listed under: the ones that set the app up, the ones a song is played
 * by, which with General are the Preferences sheet's pages, and what the app is. Their order is the categories' own.
 */
internal enum class SettingsCategoryGroup(val title: StringResource) {
    APP(Res.string.settings_category_group_app),
    PLAYING(Res.string.settings_category_group_playing),
    CAMPFIRE(Res.string.settings_group_campfire),
}

internal val SettingsCategory.group
    get() = when (this) {
        SettingsCategory.GENERAL, SettingsCategory.SYNC, SettingsCategory.MIDI, SettingsCategory.LIBRARY, SettingsCategory.FEATURES -> SettingsCategoryGroup.APP
        SettingsCategory.SONG,
        SettingsCategory.CHORDS,
        SettingsCategory.METRONOME,
        SettingsCategory.BACKING,
        SettingsCategory.AUDIENCE -> SettingsCategoryGroup.PLAYING
        SettingsCategory.ABOUT -> SettingsCategoryGroup.CAMPFIRE
    }
