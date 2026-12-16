/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_accent_color
import com.pandulapeter.campfire.presentation.resources.settings_accent_color_description
import com.pandulapeter.campfire.presentation.resources.settings_accent_color_unavailable
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_browser_tab
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_browser_tab_description
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_home_screen
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_home_screen_description
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_launcher
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_launcher_description
import com.pandulapeter.campfire.presentation.resources.settings_background_warmth_description
import com.pandulapeter.campfire.presentation.resources.settings_group_appearance
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_window
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_window_description
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language
import com.pandulapeter.campfire.presentation.resources.settings_language_choose
import com.pandulapeter.campfire.presentation.resources.settings_tooltips
import com.pandulapeter.campfire.presentation.resources.settings_tooltips_description
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.components.preferences.AccentColorChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.BackgroundWarmthSlider
import com.pandulapeter.campfire.presentation.ui.components.preferences.appLanguageName
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.takesAccent
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.preferences.ThemeColorChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.UiModeChoice
import com.pandulapeter.campfire.presentation.ui.platform.AppIconSurface
import com.pandulapeter.campfire.presentation.ui.platform.appIconSurface
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.theme.CampfireColorScheme
import com.pandulapeter.campfire.presentation.ui.theme.colorSchemePair

/**
 * The Preferences' General page, first wherever they are shown, since the theme and the language change every screen:
 * read only mode, only there while the songs are, since everything it locks is about them, then how the app looks, then
 * which language it speaks. Read only mode leads: it decides what the rest of the app is still allowed to do and is the
 * only way back out of the mode, so its mark on the song's bar opens this page.
 */
@Composable
fun GeneralPreferencesPage(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
    isPerformanceModeEnabled: Boolean,
    showDialog: (DialogType) -> Unit,
) {
    AnimatedVisibility(
        visible = userPreferences?.areSongsEnabled != false,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        PerformanceSection(
            isPerformanceModeEnabled = isPerformanceModeEnabled,
            areSetlistsEnabled = userPreferences?.areSetlistsEnabled != false,
            onPerformanceModeChanged = preferencesController::setPerformanceModeEnabled,
        )
    }
    AppearanceSection(preferencesController = preferencesController, userPreferences = userPreferences)
    LanguageSection(userPreferences = userPreferences, showDialog = showDialog)
}

@Composable
private fun AppearanceSection(
    preferencesController: PreferencesController,
    userPreferences: UserPreferences?,
) = SettingsSection(title = stringResource(Res.string.settings_group_appearance)) {
    SettingsSubsection(title = stringResource(Res.string.settings_user_interface_theme)) {
        UiModeChoice(
            selected = userPreferences?.uiMode,
            onSelected = preferencesController::setUiMode,
        )
    }
    SettingsSubsection(title = stringResource(Res.string.settings_user_interface_theme_color)) {
        ThemeColorChoice(
            uiMode = userPreferences?.uiMode,
            selected = userPreferences?.themeColor,
            onSelected = preferencesController::setThemeColor,
        )
    }
    // Campfire, and the System color on a device that hands out none, are drawn with the app's own orange, so that is
    // the disc marked while the choice is disabled; the System color of one that does has none of these.
    val isCampfire = colorSchemePair(userPreferences?.themeColor) === CampfireColorScheme
    val takesAccent = userPreferences?.themeColor?.takesAccent == true
    SettingsSubsection(
        title = stringResource(Res.string.settings_accent_color),
        description = stringResource(if (takesAccent) Res.string.settings_accent_color_description else Res.string.settings_accent_color_unavailable),
        isEnabled = takesAccent,
    ) {
        AccentColorChoice(
            uiMode = userPreferences?.uiMode,
            isEnabled = takesAccent,
            selected = if (isCampfire) UserPreferences.ThemeColor.ORANGE else userPreferences?.accentColor.takeIf { takesAccent } ?: userPreferences?.themeColor,
            onSelected = preferencesController::setAccentColor,
        )
    }
    // Named after the icon it colors, which is a different one on every platform, and described with what that
    // platform lets it do: the one thing all of them share is that a color picked here reaches the icon at all. It is
    // disabled wherever the theme is drawn in the app's own palette - that color itself, or the System color on a
    // device that hands out none - since the icon is the app's own then whichever way it is set. The System color where
    // it is honored is a color like the rest, whose launcher icon the wallpaper tints. Disabled, it shows as on, since
    // the app's own icon is then the icon of the color picked rather than the icon kept instead of it; the preference
    // itself is left as the user set it, for the next color that can reach the icon.
    appIconSurface?.let { surface ->
        SwitchListItem(
            title = surface.title(),
            description = surface.description(),
            isChecked = isCampfire || userPreferences?.isAppIconThemed == true,
            isEnabled = !isCampfire,
            onCheckedChange = preferencesController::setAppIconThemed,
        )
    }
    BackgroundWarmthSlider(
        warmth = userPreferences?.backgroundWarmth ?: 0,
        description = stringResource(Res.string.settings_background_warmth_description),
        onWarmthChanged = preferencesController::setBackgroundWarmth,
    )
    SwitchListItem(
        title = stringResource(Res.string.settings_tooltips),
        description = stringResource(Res.string.settings_tooltips_description),
        isChecked = userPreferences?.areTooltipsEnabled != false,
        onCheckedChange = preferencesController::setTooltipsEnabled,
    )
}

/**
 * The language, as a chip naming it that opens the list of every one ([DialogType.AppLanguage]), as the notation's does:
 * the list itself, a row per translation, was the longest thing on the page for a choice made once. The section keeps its
 * title, so somebody who ended up in a language they cannot read still finds the chip by the language name it shows.
 */
@Composable
private fun LanguageSection(
    userPreferences: UserPreferences?,
    showDialog: (DialogType) -> Unit,
) = SettingsSection(title = stringResource(Res.string.settings_user_interface_language)) {
    PickerChip(
        // The room a list item keeps around itself, so the chip sits under the title as the other sections' rows do.
        modifier = Modifier.padding(horizontal = LIST_ITEM_KEYLINE, vertical = 12.dp),
        text = appLanguageName(userPreferences?.language ?: AppLanguage.SYSTEM_DEFAULT),
        onClickLabel = stringResource(Res.string.settings_language_choose),
        // Over this page's sheet rather than in its place, so that picking one comes back here (DialogStack).
        onClick = { showDialog(DialogType.AppLanguage) },
    )
}

/** What the icon the theme color can reach is called on this platform. */
@Composable
private fun AppIconSurface.title() = stringResource(
    when (this) {
        AppIconSurface.LAUNCHER -> Res.string.settings_app_icon_launcher
        AppIconSurface.HOME_SCREEN -> Res.string.settings_app_icon_home_screen
        AppIconSurface.WINDOW -> Res.string.settings_app_icon_window
        AppIconSurface.BROWSER_TAB -> Res.string.settings_app_icon_browser_tab
    }
)

/** What coloring that icon does here, and where it stops. */
@Composable
private fun AppIconSurface.description() = stringResource(
    when (this) {
        AppIconSurface.LAUNCHER -> Res.string.settings_app_icon_launcher_description
        AppIconSurface.HOME_SCREEN -> Res.string.settings_app_icon_home_screen_description
        AppIconSurface.WINDOW -> Res.string.settings_app_icon_window_description
        AppIconSurface.BROWSER_TAB -> Res.string.settings_app_icon_browser_tab_description
    }
)
