/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.preference_sync_chord_names
import com.pandulapeter.campfire.presentation.resources.preference_sync_chord_names_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_colors
import com.pandulapeter.campfire.presentation.resources.preference_sync_colors_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_dock_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_features_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_instrument_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_light_or_dark
import com.pandulapeter.campfire.presentation.resources.preference_sync_light_or_dark_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_metronome_and_backing
import com.pandulapeter.campfire.presentation.resources.preference_sync_metronome_and_backing_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_pdf
import com.pandulapeter.campfire.presentation.resources.preference_sync_pdf_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_song_contents
import com.pandulapeter.campfire.presentation.resources.preference_sync_song_contents_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_song_layout
import com.pandulapeter.campfire.presentation.resources.preference_sync_song_layout_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_sorting
import com.pandulapeter.campfire.presentation.resources.preference_sync_sorting_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_text
import com.pandulapeter.campfire.presentation.resources.preference_sync_text_description
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_group_dock
import com.pandulapeter.campfire.presentation.resources.settings_instrument
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language
import org.jetbrains.compose.resources.StringResource

internal val PreferenceCategory.label: StringResource
    get() = when (this) {
        PreferenceCategory.LANGUAGE -> Res.string.settings_user_interface_language
        PreferenceCategory.COLORS -> Res.string.preference_sync_colors
        PreferenceCategory.LIGHT_OR_DARK -> Res.string.preference_sync_light_or_dark
        PreferenceCategory.FEATURES -> Res.string.settings_features
        PreferenceCategory.SORTING -> Res.string.preference_sync_sorting
        PreferenceCategory.SONG_LAYOUT -> Res.string.preference_sync_song_layout
        PreferenceCategory.TEXT -> Res.string.preference_sync_text
        PreferenceCategory.SONG_CONTENTS -> Res.string.preference_sync_song_contents
        PreferenceCategory.DOCK -> Res.string.settings_group_dock
        PreferenceCategory.CHORD_NAMES -> Res.string.preference_sync_chord_names
        PreferenceCategory.INSTRUMENT -> Res.string.settings_instrument
        PreferenceCategory.METRONOME_AND_BACKING -> Res.string.preference_sync_metronome_and_backing
        PreferenceCategory.PDF -> Res.string.preference_sync_pdf
    }

/** What the category covers, null for the one its [label] already says it of. */
internal val PreferenceCategory.description: StringResource?
    get() = when (this) {
        PreferenceCategory.LANGUAGE -> null
        PreferenceCategory.COLORS -> Res.string.preference_sync_colors_description
        PreferenceCategory.LIGHT_OR_DARK -> Res.string.preference_sync_light_or_dark_description
        PreferenceCategory.FEATURES -> Res.string.preference_sync_features_description
        PreferenceCategory.SORTING -> Res.string.preference_sync_sorting_description
        PreferenceCategory.SONG_LAYOUT -> Res.string.preference_sync_song_layout_description
        PreferenceCategory.TEXT -> Res.string.preference_sync_text_description
        PreferenceCategory.SONG_CONTENTS -> Res.string.preference_sync_song_contents_description
        PreferenceCategory.DOCK -> Res.string.preference_sync_dock_description
        PreferenceCategory.CHORD_NAMES -> Res.string.preference_sync_chord_names_description
        PreferenceCategory.INSTRUMENT -> Res.string.preference_sync_instrument_description
        PreferenceCategory.METRONOME_AND_BACKING -> Res.string.preference_sync_metronome_and_backing_description
        PreferenceCategory.PDF -> Res.string.preference_sync_pdf_description
    }
