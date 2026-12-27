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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.pandulapeter.campfire.presentation.ui.components.rememberItemPresence
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory

/**
 * A category the settings screen's list or pane draws.
 *
 * @param isShown False while the category is only on its way out, when it has no page left to open.
 * @param presence How much of the category is there, from 0 to 1.
 */
internal class SettingsCategoryPresence(
    val category: SettingsCategory,
    val isShown: Boolean,
    val presence: () -> Float,
)

/** The [categories] and the ones still leaving after their feature was switched off, in the order they are drawn in. */
@Composable
internal fun rememberSettingsCategoryPresences(categories: List<SettingsCategory>): List<SettingsCategoryPresence> = SettingsCategory.entries.mapNotNull { category ->
    key(category) {
        val isShown = category in categories
        rememberItemPresence(isShown)?.let { SettingsCategoryPresence(category = category, isShown = isShown, presence = it) }
    }
}
