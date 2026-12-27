/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.SETTINGS_CATEGORY_KEY

/**
 * What of the settings screen lasts the session: its open category, where each category's page is scrolled to, and the two
 * ways the categories are listed, which are of different heights: the narrow window's list and the wide one's pane.
 */
class SettingsSession(private val savedStateStore: SavedStateStore) {

    private var openCategory by mutableStateOf(savedStateStore.restore<SettingsCategory?>(SETTINGS_CATEGORY_KEY))

    /**
     * See [Navigator.settingsCategory]. Saved with the back stack, so that a process the system ends behind a page comes back
     * on it, with the question it was asking.
     */
    var category: SettingsCategory?
        get() = openCategory
        set(value) {
            openCategory = value
            savedStateStore.persist(SETTINGS_CATEGORY_KEY, value)
        }

    val pages = SettingsCategory.entries.associateWith { ScrollPosition() }

    val list = ScrollPosition()

    val pane = ScrollPosition()
}
