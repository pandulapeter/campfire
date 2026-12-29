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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_message
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_title
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds_description
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline_description
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.preferences.AccentColorSetting

/**
 * "How should chords look?": the two switches of Settings that decide it, under a few lines of a song redrawn with each
 * ([look]). Only asked with the chords on. The chords are written as [look] says, whose notation is the next page's
 * question, and that page keeps the same preview in its place ([OnboardingPreviewLayer]).
 */
@Composable
internal fun ChordsStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    previewModifier: Modifier,
    look: OnboardingChordLook,
    uiMode: UiMode?,
    themeColor: UserPreferences.ThemeColor?,
    accentColor: UserPreferences.ThemeColor?,
    isCompact: Boolean,
    onChordsInlineChanged: (Boolean) -> Unit,
    onChordBackgroundsChanged: (Boolean) -> Unit,
    onAccentColorSelected: (UserPreferences.ThemeColor) -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_chords_title),
    message = stringResource(Res.string.onboarding_chords_message),
    isCompact = isCompact,
    preview = { OnboardingSongPreview(modifier = previewModifier, look = look) },
) {
    Column {
        SwitchListItem(
            title = stringResource(Res.string.settings_show_chords_inline),
            description = stringResource(Res.string.settings_show_chords_inline_description),
            isChecked = look.areChordsInline,
            onCheckedChange = onChordsInlineChanged,
        )
        SwitchListItem(
            title = stringResource(Res.string.settings_chord_backgrounds),
            description = stringResource(Res.string.settings_chord_backgrounds_description),
            isChecked = look.areChordBackgroundsShown,
            onCheckedChange = onChordBackgroundsChanged,
        )
        AccentColorSetting(
            uiMode = uiMode,
            themeColor = themeColor,
            accentColor = accentColor,
            shouldApplyPadding = false,
            onSelected = onAccentColorSelected,
        )
    }
}
