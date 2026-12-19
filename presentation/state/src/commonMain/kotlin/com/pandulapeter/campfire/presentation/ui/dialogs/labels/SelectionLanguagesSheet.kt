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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_selection_count
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * The languages of the songs ticked in the selection mode ([LanguagesSheet]), written the way [SelectionTagsSheet] writes
 * their tags, a tap at a time: each song keeps its own languages, less the one turned off or with the one turned on
 * after them.
 */
@Composable
fun SelectionLanguagesSheet(
    libraryState: LibraryState,
    preferencesController: PreferencesController,
    songRenderer: SongRenderer,
    setSelectionLanguages: (fileNames: List<String>, added: Set<String>, removed: Set<String>) -> Unit,
    onDismiss: () -> Unit,
    dialog: DialogType.SelectionLanguages,
) {
    val songsByFileName by libraryState.songsByFileName.collectAsStateWithLifecycle()
    val songs = remember(dialog) { dialog.songFileNames.mapNotNull { songsByFileName[it] } }
    val originalCodes = remember(songs) { songs.associate { it.fileName to it.languages.toSet() } }
    LanguagesSheet(
        libraryLanguagesFlow = libraryState.languages,
        preferencesController = preferencesController,
        songRenderer = songRenderer,
        songs = songs,
        sheetKey = dialog.songFileNames.joinToString(),
        subtitle = pluralTextResource(Res.plurals.songs_selection_count, dialog.songFileNames.size, dialog.songFileNames.size.grouped()),
        onDismiss = onDismiss,
        onChange = { draft, code ->
            val write = BulkRowWrite.of(state = draft.stateOf(code), key = code, fileNames = dialog.songFileNames, originalKeys = originalCodes)
            setSelectionLanguages(write.addTo, setOf(code), emptySet())
            setSelectionLanguages(write.removeFrom, emptySet(), setOf(code))
        },
    )
}
