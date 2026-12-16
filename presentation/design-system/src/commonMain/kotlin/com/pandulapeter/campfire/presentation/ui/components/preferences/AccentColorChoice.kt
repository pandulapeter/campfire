/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.preferences

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.controls.ColorChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.ColorChoiceOption
import com.pandulapeter.campfire.presentation.ui.theme.accent
import com.pandulapeter.campfire.presentation.ui.theme.isDarkTheme

/**
 * Every color the theme's second accent can be drawn in, in the order of the [ThemeColorChoice] it stands under.
 *
 * @param uiMode The mode the app is drawn in, which decides the half of each accent the discs are filled with.
 */
@Composable
fun AccentColorChoice(
    modifier: Modifier = Modifier,
    uiMode: UserPreferences.UiMode?,
    isEnabled: Boolean,
    selected: UserPreferences.ThemeColor?,
    onSelected: (UserPreferences.ThemeColor) -> Unit,
) {
    // The opposite half of each, as the theme colors' discs are.
    val isDarkTheme = uiMode.isDarkTheme()
    ColorChoice(
        modifier = modifier,
        options = UserPreferences.ThemeColor.entries.mapNotNull { themeColor ->
            themeColor.accent?.let { accent ->
                ColorChoiceOption(
                    value = themeColor,
                    color = if (isDarkTheme) accent.light else accent.dark,
                    contentColor = if (isDarkTheme) Color.White else Color.Black,
                    label = themeColor.label(),
                )
            }
        },
        isEnabled = isEnabled,
        selected = selected,
        onSelected = onSelected,
    )
}
