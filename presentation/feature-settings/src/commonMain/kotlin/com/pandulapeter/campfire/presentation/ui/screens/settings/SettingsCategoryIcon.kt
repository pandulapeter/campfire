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

import com.pandulapeter.campfire.presentation.resources.ic_midi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_folder
import com.pandulapeter.campfire.presentation.resources.ic_info
import com.pandulapeter.campfire.presentation.resources.ic_sync
import com.pandulapeter.campfire.presentation.resources.ic_toggle_on
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.PreferencesPageIcon
import org.jetbrains.compose.resources.painterResource

/**
 * The icon of a category of the settings screen, so that it is found at a glance rather than read: the Preferences'
 * categories have the icons of their pages' buttons in the sheet, so a page is recognized
 * in both places.
 *
 * @param isKeyboard Whether the Chords category's icon is the keyboard's, as the Chords screen's is.
 */
@Composable
internal fun SettingsCategoryIcon(
    category: SettingsCategory,
    isKeyboard: Boolean,
) = when (category) {
    SettingsCategory.GENERAL -> PreferencesPageIcon(page = PreferencesPage.GENERAL, isKeyboard = isKeyboard)
    SettingsCategory.SONG -> PreferencesPageIcon(page = PreferencesPage.SONG, isKeyboard = isKeyboard)
    SettingsCategory.CHORDS -> PreferencesPageIcon(page = PreferencesPage.CHORDS, isKeyboard = isKeyboard)
    SettingsCategory.METRONOME -> PreferencesPageIcon(page = PreferencesPage.METRONOME, isKeyboard = isKeyboard)
    SettingsCategory.BACKING -> PreferencesPageIcon(page = PreferencesPage.BACKING, isKeyboard = isKeyboard)
    SettingsCategory.AUDIENCE -> PreferencesPageIcon(page = PreferencesPage.AUDIENCE, isKeyboard = isKeyboard)
    SettingsCategory.SYNC -> Icon(painter = painterResource(Res.drawable.ic_sync), contentDescription = null)
    SettingsCategory.MIDI -> Icon(painter = painterResource(Res.drawable.ic_midi), contentDescription = null)
    SettingsCategory.LIBRARY -> Icon(painter = painterResource(Res.drawable.ic_folder), contentDescription = null)
    SettingsCategory.FEATURES -> Icon(painter = painterResource(Res.drawable.ic_toggle_on), contentDescription = null)
    SettingsCategory.ABOUT -> Icon(painter = painterResource(Res.drawable.ic_info), contentDescription = null)
}
