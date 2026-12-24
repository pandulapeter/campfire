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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.settings_audience_background
import com.pandulapeter.campfire.presentation.resources.settings_audience_background_dark
import com.pandulapeter.campfire.presentation.resources.settings_audience_background_description
import com.pandulapeter.campfire.presentation.resources.settings_audience_background_light
import com.pandulapeter.campfire.presentation.resources.settings_audience_chords_description
import com.pandulapeter.campfire.presentation.resources.settings_audience_played_section
import com.pandulapeter.campfire.presentation.resources.settings_audience_played_section_description
import com.pandulapeter.campfire.presentation.resources.settings_audience_section_names
import com.pandulapeter.campfire.presentation.resources.settings_audience_section_names_description
import com.pandulapeter.campfire.presentation.resources.settings_audience_title
import com.pandulapeter.campfire.presentation.resources.settings_audience_title_description
import com.pandulapeter.campfire.presentation.resources.settings_audience_wordless_sections
import com.pandulapeter.campfire.presentation.resources.settings_audience_wordless_sections_description
import com.pandulapeter.campfire.presentation.resources.settings_group_appearance
import com.pandulapeter.campfire.presentation.resources.settings_group_audience_contents
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * The Preferences' Audience page: how the audience screen looks, and what of a song is left out of it. The text has no
 * size to set, being as large as fits, and a blackout is the song's own bar's to say.
 */
@Composable
fun AudiencePreferencesPage(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) {
    AudienceAppearanceSection(userPreferences = userPreferences, preferencesController = preferencesController)
    AudienceContentsSection(userPreferences = userPreferences, preferencesController = preferencesController)
}

@Composable
private fun AudienceAppearanceSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.settings_group_appearance)) {
    SettingsSubsection(
        title = stringResource(Res.string.settings_audience_background),
        description = stringResource(Res.string.settings_audience_background_description),
    ) {
        SegmentedChoice(
            options = listOf(
                false to stringResource(Res.string.settings_audience_background_dark),
                true to stringResource(Res.string.settings_audience_background_light),
            ),
            selected = userPreferences?.audienceSettings?.isLight,
            onSelected = { preferencesController.updateAudienceSettings { copy(isLight = it) } },
        )
    }
}

@Composable
private fun AudienceContentsSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.settings_group_audience_contents)) {
    SwitchListItem(
        title = stringResource(Res.string.chords),
        description = stringResource(Res.string.settings_audience_chords_description),
        isChecked = userPreferences?.audienceSettings?.areChordsShown == true,
        onCheckedChange = { preferencesController.updateAudienceSettings { copy(areChordsShown = it) } },
    )
    SwitchListItem(
        title = stringResource(Res.string.settings_audience_section_names),
        description = stringResource(Res.string.settings_audience_section_names_description),
        isChecked = userPreferences?.audienceSettings?.areSectionNamesShown != false,
        onCheckedChange = { preferencesController.updateAudienceSettings { copy(areSectionNamesShown = it) } },
    )
    AnimatedSettingsRow(isVisible = isAudienceWordlessSectionsRowShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_audience_wordless_sections),
            description = stringResource(Res.string.settings_audience_wordless_sections_description),
            isChecked = userPreferences?.audienceSettings?.areWordlessSectionsShown != false,
            onCheckedChange = { preferencesController.updateAudienceSettings { copy(areWordlessSectionsShown = it) } },
        )
    }
    SwitchListItem(
        title = stringResource(Res.string.settings_audience_title),
        description = stringResource(Res.string.settings_audience_title_description),
        isChecked = userPreferences?.audienceSettings?.isTitleShown != false,
        onCheckedChange = { preferencesController.updateAudienceSettings { copy(isTitleShown = it) } },
    )
    AnimatedSettingsRow(isVisible = isAudiencePlayedSectionRowShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_audience_played_section),
            description = stringResource(Res.string.settings_audience_played_section_description),
            isChecked = userPreferences?.audienceSettings?.isPlayedSectionHighlighted != false,
            onCheckedChange = { preferencesController.updateAudienceSettings { copy(isPlayedSectionHighlighted = it) } },
        )
    }
}
