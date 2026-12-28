/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.song.EditedSongs
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.repository.api.SongRepository
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Stands in for the song list that sync tells to read the library again, and records what it was told: how many whole
 * rescans, and which files it was asked to refresh. [onRescan] runs on every rescan, which is where a test sees what the
 * library held at that moment. The list has been read unless a test says otherwise through [songs], and
 * [onLoadIfNeeded] is where it finishes a read it left going.
 */
internal class RecordingSongRepository(
    private val onRescan: () -> Unit = {},
    override val songs: MutableStateFlow<DataState<List<Song>>> = MutableStateFlow(DataState.Idle(emptyList())),
    private val onLoadIfNeeded: suspend () -> Unit = {},
    private val onRefresh: suspend (Set<String>) -> Unit = {},
    /** The song files of the folder, read or not; null where a test never asks. */
    private val songFileNames: (() -> Set<String>)? = null,
) : SongRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    override suspend fun loadSongsIfNeeded(): List<Song>? {
        onLoadIfNeeded()
        return songs.value.data
    }

    override suspend fun loadSongFileSizes(): Map<String, Long> = songFileNames?.invoke()?.associateWith { 0L } ?: throw UnsupportedOperationException()

    override suspend fun rescan() {
        rescanCount++
        onRescan()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        onRefresh(fileNames)
        refreshed += fileNames
    }

    override suspend fun adoptImported(songs: Collection<Song>) = throw UnsupportedOperationException()

    override suspend fun saveSong(content: SongContent, expectedText: String): Boolean = throw UnsupportedOperationException()

    override suspend fun saveEditedSong(content: SongContent, startingTextHash: String?): String? = throw UnsupportedOperationException()

    override suspend fun createSong(title: String, artist: String, text: String): Song = throw UnsupportedOperationException()

    override fun importFileName(fallbackTitle: String, text: String): String = throw UnsupportedOperationException()

    override suspend fun noteImporting(fileNames: Collection<String>): Unit = throw UnsupportedOperationException()

    override suspend fun confirmRestored(fileName: String, text: String): Boolean = throw UnsupportedOperationException()

    override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song =
        throw UnsupportedOperationException()

    override suspend fun copySongToItsName(song: Song): SongCopy? = throw UnsupportedOperationException()

    override suspend fun finishSongRename(fileName: String, copy: SongCopy, shouldKeepOldFile: Boolean): Unit = throw UnsupportedOperationException()

    override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) = throw UnsupportedOperationException()
    override suspend fun deleteAllSongs(): Unit = throw UnsupportedOperationException()

    override suspend fun editSongs(fileNames: Collection<String>, edit: (text: String) -> String): EditedSongs =
        throw UnsupportedOperationException()
}
