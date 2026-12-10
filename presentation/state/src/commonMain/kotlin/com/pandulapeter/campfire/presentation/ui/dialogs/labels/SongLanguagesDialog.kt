/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing
import kotlinx.coroutines.flow.StateFlow

/** The languages of one song ([LanguagesSheet]), named under the sheet's title the way its tags' sheet names it. */
@Composable
fun SongLanguagesDialog(
    libraryLanguages: StateFlow<List<SongLanguage>>,
    preferencesController: PreferencesController,
    songRenderer: SongRenderer,
    songMetadataEditing: SongMetadataEditing,
    onDismiss: () -> Unit,
    dialog: DialogType.SongLanguages,
) = LanguagesSheet(
    libraryLanguagesFlow = libraryLanguages,
    preferencesController = preferencesController,
    songRenderer = songRenderer,
    songs = listOf(dialog.song),
    sheetKey = dialog.song.fileName,
    subtitle = songLabel(dialog.song),
    onDismiss = onDismiss,
    // A language ticked and unticked again in the same sheet was never in the song's own list, and still has to come off.
    onChange = { draft, _ ->
        songMetadataEditing.setSongLanguages(target = dialog.target, codes = draft.onKeys.toList(), offeredCodes = draft.keys.toList())
    },
)
