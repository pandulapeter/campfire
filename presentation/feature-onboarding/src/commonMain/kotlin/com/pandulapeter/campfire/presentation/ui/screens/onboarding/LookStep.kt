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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.takesAccent
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_look_message
import com.pandulapeter.campfire.presentation.resources.onboarding_look_title
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color
import com.pandulapeter.campfire.presentation.ui.components.preferences.AccentColorSetting
import com.pandulapeter.campfire.presentation.ui.components.preferences.BackgroundWarmthSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.components.preferences.ThemeColorChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.UiModeChoice

/**
 * "Pick a look", the first thing a newcomer gets to make their own: the theme, its colors, and how far it is turned towards
 * sepia, the settings screen's own controls. The onboarding is drawn in the app's theme, so the page itself shows what each
 * tap changes, all but the accent: nothing on the page is drawn in it, so a line of a song, whose chords are, comes and
 * goes with the accent's own choice.
 */
@Composable
internal fun LookStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    uiMode: UiMode?,
    themeColor: UserPreferences.ThemeColor?,
    accentColor: UserPreferences.ThemeColor?,
    backgroundWarmth: Int,
    chordLook: OnboardingChordLook,
    isCompact: Boolean,
    onUiModeSelected: (UiMode) -> Unit,
    onThemeColorSelected: (UserPreferences.ThemeColor) -> Unit,
    onAccentColorSelected: (UserPreferences.ThemeColor) -> Unit,
    onBackgroundWarmthChanged: (Int) -> Unit,
) = BoxWithConstraints(modifier = modifier) {
    val isAccentOffered = themeColor?.takesAccent == true
    val isPreviewBesideWarmth = maxWidth >= PREVIEW_BESIDE_WARMTH_WIDTH
    OnboardingPage(
        markModifier = markModifier,
        title = stringResource(Res.string.onboarding_look_title),
        message = stringResource(Res.string.onboarding_look_message),
        isCompact = isCompact,
    ) {
        SettingsSubsection(
            title = stringResource(Res.string.settings_user_interface_theme),
            shouldApplyPadding = false,
        ) {
            UiModeChoice(
                selected = uiMode,
                onSelected = onUiModeSelected,
            )
        }
        // One answer to the page, which would space the accent and the preview from the color even while they are on their
        // way out. The preview is over the accents, so that a phone still has it in view while one is picked.
        Column {
            SettingsSubsection(
                title = stringResource(Res.string.settings_user_interface_theme_color),
                shouldApplyPadding = false,
            ) {
                ThemeColorChoice(
                    uiMode = uiMode,
                    selected = themeColor,
                    onSelected = onThemeColorSelected,
                )
            }
            if (!isPreviewBesideWarmth) {
                AnimatedVisibility(
                    visible = isAccentOffered,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    OnboardingSongPreview(
                        modifier = Modifier.padding(top = 16.dp),
                        look = chordLook,
                        lineCount = 1,
                    )
                }
            }
            AccentColorSetting(
                uiMode = uiMode,
                themeColor = themeColor,
                accentColor = accentColor,
                shouldApplyPadding = false,
                topGap = 16.dp,
                onSelected = onAccentColorSelected,
            )
        }
        BoxWithConstraints {
            val previewWidth = maxWidth * PREVIEW_SHARE
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackgroundWarmthSlider(
                    modifier = Modifier.weight(1f),
                    warmth = backgroundWarmth,
                    shouldApplyPadding = false,
                    onWarmthChanged = onBackgroundWarmthChanged,
                )
                AnimatedVisibility(
                    visible = isPreviewBesideWarmth && isAccentOffered,
                    enter = fadeIn() + expandIn(expandFrom = Alignment.CenterStart),
                    exit = fadeOut() + shrinkOut(shrinkTowards = Alignment.CenterStart),
                ) {
                    OnboardingSongPreview(
                        modifier = Modifier.width(previewWidth),
                        look = chordLook,
                        lineCount = 1,
                    )
                }
            }
        }
    }
}

/**
 * The least width the preview stands beside the sepia slider at, rather than in a row of its own, which would push the
 * slider off the page in the desktop's default window once an accent is offered.
 */
private val PREVIEW_BESIDE_WARMTH_WIDTH = 720.dp

/** The preview's share of the slider's row, so that its line fits on one line. */
private const val PREVIEW_SHARE = 0.55f
