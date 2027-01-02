/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.resources.settings_summary_midi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Badge
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_summary_about
import com.pandulapeter.campfire.presentation.resources.settings_summary_audience
import com.pandulapeter.campfire.presentation.resources.settings_summary_backing
import com.pandulapeter.campfire.presentation.resources.settings_summary_chords
import com.pandulapeter.campfire.presentation.resources.settings_summary_features
import com.pandulapeter.campfire.presentation.resources.settings_summary_general
import com.pandulapeter.campfire.presentation.resources.settings_summary_library
import com.pandulapeter.campfire.presentation.resources.settings_summary_metronome
import com.pandulapeter.campfire.presentation.resources.settings_summary_song
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.components.collapsingVertically
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.sync.SyncController

/**
 * What the settings screen opens on where the window is too narrow for a page beside its [SettingsCategoryPane]: every
 * category at once, under its group's title, with a line saying what is in it, so that a setting is found without opening
 * the pages one by one. Sync's line says how sync is doing instead, as that is what one mostly comes to see.
 *
 * @param isKeyboard Whether the Chords category's icon is the keyboard's, as the Chords screen's is.
 * @param badgedCategory A category holding something that waits for an answer, marked with a dot.
 */
@Composable
internal fun SettingsCategoryList(
    modifier: Modifier = Modifier,
    categories: List<SettingsCategory>,
    badgedCategory: SettingsCategory?,
    isKeyboard: Boolean,
    syncController: SyncController,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    onCategorySelected: (SettingsCategory) -> Unit,
) = SettingsCategoryPage(
    modifier = modifier,
    scrollState = scrollState,
    contentPadding = contentPadding,
) {
    rememberSettingsCategoryPresences(categories).groupBy { it.category.group }.forEach { (group, items) ->
        key(group) {
            SettingsSection(title = stringResource(group.title)) {
                items.forEach { item ->
                    key(item.category) {
                        CampfireListItem(
                            modifier = Modifier.collapsingVertically(item.presence),
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { WholeWordText(text = item.category.label()) },
                            supportingContent = { WholeWordText(text = item.category.summary(syncController)) },
                            leadingContent = { SettingsCategoryIcon(category = item.category, isKeyboard = isKeyboard) },
                            trailingContent = if (item.category == badgedCategory) ({ Badge() }) else null,
                            isEnabled = item.isShown,
                            onClick = { onCategorySelected(item.category) },
                        )
                    }
                }
            }
        }
    }
}

/** What is on a category's page, or how sync is doing. */
@Composable
private fun SettingsCategory.summary(syncController: SyncController) = when (this) {
    SettingsCategory.GENERAL -> stringResource(Res.string.settings_summary_general)
    SettingsCategory.SYNC -> syncSummary(syncController)
    SettingsCategory.MIDI -> stringResource(Res.string.settings_summary_midi)
    SettingsCategory.LIBRARY -> stringResource(Res.string.settings_summary_library)
    SettingsCategory.FEATURES -> stringResource(Res.string.settings_summary_features)
    SettingsCategory.SONG -> stringResource(Res.string.settings_summary_song)
    SettingsCategory.CHORDS -> stringResource(Res.string.settings_summary_chords)
    SettingsCategory.METRONOME -> stringResource(Res.string.settings_summary_metronome)
    SettingsCategory.BACKING -> stringResource(Res.string.settings_summary_backing)
    SettingsCategory.AUDIENCE -> stringResource(Res.string.settings_summary_audience)
    SettingsCategory.ABOUT -> stringResource(Res.string.settings_summary_about)
}
