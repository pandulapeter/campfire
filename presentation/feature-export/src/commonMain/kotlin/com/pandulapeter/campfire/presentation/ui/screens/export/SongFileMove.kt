/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongFileReadings
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.SongSavePart
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.songSaveOf
import com.pandulapeter.campfire.presentation.ui.playing.writtenInto
import com.pandulapeter.campfire.presentation.ui.print.PrintSource

/** How the one song [dialog] exports plays now, from the library's own listing of it rather than the one the screen opened with; null for a setlist or several songs. */
@Composable
internal fun rememberExportedPlayback(holders: ExportHolders, dialog: DialogType.Export): SongPlayback? {
    val songs by holders.libraryState.songsByFileName.collectAsStateWithLifecycle()
    val overrides by holders.overrides.playingOverrides.collectAsStateWithLifecycle()
    if (dialog.setlist != null || dialog.songs.isNotEmpty()) return null
    val song = dialog.song?.let { songs[it.fileName] } ?: return null
    return songPlaybackOf(song = song, setlistFileName = dialog.songSetlistFileName, overrides = overrides)
}

/**
 * Writes the key, tempo, and capo the song of [dialog] is played with into its file, which is all its link carries
 * ([PlayingOverrides.saveIntoSong]). Null, and nothing offered, where the file says them already or cannot say them for
 * this reader, for a setlist, whose link carries them itself, for a followed song, and in read only mode.
 */
@Composable
internal fun rememberMoveToSongFile(holders: ExportHolders, dialog: DialogType.Export, source: PrintSource?): (() -> Unit)? {
    val preferences by holders.userPreferences.collectAsStateWithLifecycle()
    val isReadOnly by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val songs by holders.libraryState.songsByFileName.collectAsStateWithLifecycle()
    val overrides by holders.overrides.playingOverrides.collectAsStateWithLifecycle()
    val playback = rememberExportedPlayback(holders, dialog) ?: return null
    val song = dialog.song?.let { songs[it.fileName] } ?: return null
    val text = source?.songs?.singleOrNull()?.text ?: return null
    val read = overrides.readingOf(song)
    val isWritable = remember(playback, preferences, text, read) {
        val file = SongFileReadings(text = text, selectors = preferences?.instrument?.selectors.orEmpty())
        songSaveOf(playback, preferences, SongSavePart.EVERYTHING, isKeyShown = dialog.songSetlistFileName != null)?.writtenInto(file, read) != null
    }
    if (isReadOnly || !isWritable || FollowedName.isFollowed(song.fileName)) return null
    return {
        println("Share screen: move how the song is played to its file")
        holders.overrides.saveIntoSong(songFileName = song.fileName, setlistFileName = dialog.songSetlistFileName, part = SongSavePart.EVERYTHING)
    }
}
