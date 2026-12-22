/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController

/**
 * The [SongActionHandler] of a screen, which hands every song menu on it to the holders that answer it. Edit opens the
 * editor with its caret on the line [startLineOf] names, asked as it is pressed: song details' line being read. Its
 * keys reach a followed song as they do any other, and neither edit it nor put it into a setlist of the library's.
 */
@Composable
fun rememberSongActionHandler(
    editorSession: EditorSession,
    songFilesController: SongFilesController,
    dialogHost: DialogHost,
    followedLinksController: FollowedLinksController,
    startLineOf: (Song) -> Int? = { null },
): SongActionHandler {
    val currentStartLineOf by rememberUpdatedState(startLineOf)
    return remember(editorSession, songFilesController, dialogHost, followedLinksController) { songActionHandler(editorSession, songFilesController, dialogHost, followedLinksController) { currentStartLineOf(it) } }
}

private fun songActionHandler(
    editorSession: EditorSession,
    songFilesController: SongFilesController,
    dialogHost: DialogHost,
    followedLinksController: FollowedLinksController,
    startLineOf: (Song) -> Int?,
) = object : SongActionHandler {
    override fun edit(song: Song) {
        if (!FollowedName.isFollowed(song.fileName)) editorSession.openEditor(song.fileName, startLine = startLineOf(song))
    }

    override fun updateFileName(song: Song) {
        songFilesController.updateSongFileName(song)
    }

    override fun duplicate(song: Song) {
        songFilesController.showDuplicateSongDialog(song)
    }

    override fun export(song: Song, setlistFileName: String?) {
        dialogHost.showDialog(DialogType.Export(song = song, songSetlistFileName = setlistFileName))
    }

    override fun delete(song: Song) {
        dialogHost.showDialog(DialogType.DeleteSong(song))
    }

    override fun followedLinkOf(song: Song) = followedLinksController.linkOf(song)

    override fun saveCopy(song: Song) {
        FollowedName.parse(song.fileName)?.let { followedLinksController.saveCopy(it.key) }
    }

    override fun unfollow(song: Song) {
        FollowedName.parse(song.fileName)?.let { dialogHost.showDialog(DialogType.Unfollow(key = it.key, title = song.title)) }
    }

    override fun chooseSetlists(song: Song, setlistFileName: String?) {
        if (!FollowedName.isFollowed(song.fileName)) dialogHost.showDialog(DialogType.SetlistPicker(song = song, setlistFileName = setlistFileName))
    }
}
