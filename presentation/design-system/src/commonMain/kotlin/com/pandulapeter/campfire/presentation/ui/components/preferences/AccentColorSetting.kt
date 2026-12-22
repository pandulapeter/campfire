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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.takesAccent
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_accent_color
import com.pandulapeter.campfire.presentation.ui.components.controls.ColorChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.ColorChoiceOption
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.theme.accent
import com.pandulapeter.campfire.presentation.ui.theme.isDarkTheme

/**
 * The color the theme's second accent is drawn in, in the order of the [ThemeColorChoice] it stands under, as the
 * settings screen and the onboarding both offer it. It is only there beside a theme color that takes one, coming and
 * going as that changes.
 *
 * @param uiMode The mode the app is drawn in, which decides the half of each accent the discs are filled with.
 * @param accentColor The stored choice, null while the accent is [themeColor] itself.
 * @param topGap Room above it that comes and goes with it, for a place that spaces its settings itself: spacing between
 *   the two would leave in one frame at the end.
 */
@Composable
fun AccentColorSetting(
    modifier: Modifier = Modifier,
    uiMode: UiMode?,
    themeColor: UserPreferences.ThemeColor?,
    accentColor: UserPreferences.ThemeColor?,
    description: String? = null,
    shouldApplyPadding: Boolean = true,
    topGap: Dp = 0.dp,
    onSelected: (UserPreferences.ThemeColor) -> Unit,
) = AnimatedVisibility(
    modifier = modifier,
    visible = themeColor?.takesAccent == true,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    SettingsSubsection(
        modifier = Modifier.padding(top = topGap),
        title = stringResource(Res.string.settings_accent_color),
        description = description,
        shouldApplyPadding = shouldApplyPadding,
    ) {
        // The opposite half of each, as the theme colors' discs are.
        val isDarkTheme = uiMode.isDarkTheme()
        ColorChoice(
            options = UserPreferences.ThemeColor.entries.mapNotNull { color ->
                color.accent?.let { accent ->
                    ColorChoiceOption(
                        value = color,
                        color = if (isDarkTheme) accent.light else accent.dark,
                        contentColor = if (isDarkTheme) Color.White else Color.Black,
                        // With the setting's name, as the theme colors' discs right above have the same names.
                        label = listOf(stringResource(Res.string.settings_accent_color), color.label()).joinIsolated(" · "),
                    )
                }
            },
            selected = accentColor ?: themeColor,
            onSelected = onSelected,
        )
    }
}
