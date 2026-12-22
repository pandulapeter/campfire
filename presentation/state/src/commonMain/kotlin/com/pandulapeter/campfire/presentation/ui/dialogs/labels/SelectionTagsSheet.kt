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
 * The tags of the songs ticked in the selection mode ([TagsSheet]), subtitled with how many there are. Each tap is
 * written into all of them at once ([BulkRowWrite]): a tag turned on goes onto every one of them, one turned off comes
 * off every one of them, and a row tapped back to half ticked puts each song back as it was. A song that left the
 * library while the sheet was open is skipped.
 */
@Composable
fun SelectionTagsSheet(
    libraryState: LibraryState,
    preferencesController: PreferencesController,
    songRenderer: SongRenderer,
    setSelectionTags: (fileNames: List<String>, added: List<String>, removed: Set<String>) -> Unit,
    onDismiss: () -> Unit,
    dialog: DialogType.SelectionTags,
) {
    val songsByFileName by libraryState.songsByFileName.collectAsStateWithLifecycle()
    val tagsByFileName = remember(dialog) { dialog.songFileNames.mapNotNull { fileName -> songsByFileName[fileName]?.let { fileName to it.tags } }.toMap() }
    val originalKeys = remember(tagsByFileName) { tagsByFileName.mapValues { (_, tags) -> tags.mapTo(hashSetOf()) { it.lowercase() } } }
    TagsSheet(
        libraryTagsFlow = libraryState.libraryTags,
        preferencesController = preferencesController,
        songRenderer = songRenderer,
        tagsPerSong = tagsByFileName.values.toList(),
        sheetKey = dialog.songFileNames.joinToString(),
        subtitle = pluralTextResource(Res.plurals.songs_selection_count, dialog.songFileNames.size, dialog.songFileNames.size.grouped()),
        onDismiss = onDismiss,
        onChange = { draft, key, spellings ->
            val write = BulkRowWrite.of(state = draft.stateOf(key), key = key, fileNames = dialog.songFileNames, originalKeys = originalKeys)
            spellings[key]?.let { tag -> setSelectionTags(write.addTo, listOf(tag), emptySet()) }
            setSelectionTags(write.removeFrom, emptyList(), setOf(key))
        },
    )
}
