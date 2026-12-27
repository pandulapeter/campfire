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

import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition

/**
 * What of the settings screen lasts the session besides its category: where each category's page is scrolled to, and the
 * two ways the categories are listed, which are of different heights: the narrow window's list and the wide one's pane.
 */
class SettingsSession {

    val pages = SettingsCategory.entries.associateWith { ScrollPosition() }

    val list = ScrollPosition()

    val pane = ScrollPosition()
}
