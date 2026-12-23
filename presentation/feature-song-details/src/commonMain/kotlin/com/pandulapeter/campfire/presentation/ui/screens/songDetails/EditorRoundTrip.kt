/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.imageSizesOf
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongActionHandler
import com.pandulapeter.campfire.presentation.ui.tabs.readerTextOf
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading

/**
 * The song actions of song details, whose Edit opens the editor on the line being read in the page [current] (of the
 * song [fileName]), and the way back from the editor to the line it was left at ([EditorReturnEffect]). The page lays
 * out the song as its reader reads it ([preferences]), so its lines are found in that text: the same lines as the
 * file's [songTexts], but with the sections written for another instrument left out, which counts its blocks otherwise.
 */
@Composable
internal fun rememberEditorRoundTrip(
    holders: SongDetailsHolders,
    current: CurrentSongPage,
    fileName: String?,
    songTexts: Map<String, String>,
    preferences: UserPreferences?,
    showsChords: Boolean,
    isContinuous: Boolean,
): SongActionHandler {
    val tabReading = rememberTabReading(preferences)
    val imageLoader = LocalSongImageLoader.current
    val imageSizes = remember(imageLoader) { { text: String -> imageSizesOf(text, imageLoader.sizes.value) } }
    EditorReturnEffect(holders.editorSession.editorReturn, current, fileName, tabReading, showsChords, isContinuous, imageSizes)
    return rememberSongActionHandler(holders.editorSession, holders.songFilesController, holders.dialogHost, holders.followedLinksController) { song ->
        current.readingLineOf(songTexts[song.fileName]?.let { tabReading?.readerTextOf(it) ?: it }, showsChords, imageSizes)
    }
}
