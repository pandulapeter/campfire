/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_language
import com.pandulapeter.campfire.presentation.resources.onboarding_language
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_message
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_message_import
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color
import com.pandulapeter.campfire.presentation.ui.components.preferences.ThemeColorChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.UiModeChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.appLanguageName
import com.pandulapeter.campfire.presentation.ui.settingsPage.COLOR_SUBSECTION_CONTROL_GAP
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import org.jetbrains.compose.resources.painterResource

/**
 * The welcome: the greeting, whose message says for every page that its answers can be changed in Settings, so that none
 * of the later ones has to say it again; the language, behind a button that opens the list in a sheet, so that somebody
 * greeted in the wrong one can change it before reading on; and the theme and its color, which the page itself is drawn
 * in, so that the first tap already changes the app. The accent is asked where it shows ([ChordsStep]).
 *
 * @param waitingImportName What a first run was opened with, a bandmate's shared setlist above all, which the message then
 *   says comes after the questions: greeted with nothing but questions, its opener would think the link had not worked.
 */
@Composable
internal fun WelcomeStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    language: AppLanguage?,
    waitingImportName: String?,
    isCompact: Boolean,
    uiMode: UiMode?,
    themeColor: UserPreferences.ThemeColor?,
    onLanguageClicked: () -> Unit,
    onUiModeSelected: (UiMode) -> Unit,
    onThemeColorSelected: (UserPreferences.ThemeColor) -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_welcome_title),
    message = if (waitingImportName == null) {
        stringResource(Res.string.onboarding_welcome_message)
    } else {
        textResource(Res.string.onboarding_welcome_message_import, waitingImportName)
    },
    isCompact = isCompact,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        OutlinedButton(
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            onClick = onLanguageClicked,
        ) {
            Icon(
                modifier = Modifier.size(ButtonDefaults.IconSize),
                painter = painterResource(Res.drawable.ic_language),
                contentDescription = null,
            )
            Text(
                modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                text = textResource(Res.string.onboarding_language, appLanguageName(language ?: AppLanguage.SYSTEM_DEFAULT)),
            )
        }
    }
    SettingsSubsection(
        title = stringResource(Res.string.settings_user_interface_theme),
        shouldApplyPadding = false,
    ) {
        UiModeChoice(
            selected = uiMode,
            onSelected = onUiModeSelected,
        )
    }
    SettingsSubsection(
        title = stringResource(Res.string.settings_user_interface_theme_color),
        shouldApplyPadding = false,
        controlGap = COLOR_SUBSECTION_CONTROL_GAP,
    ) {
        ThemeColorChoice(
            uiMode = uiMode,
            selected = themeColor,
            onSelected = onThemeColorSelected,
        )
    }
}
