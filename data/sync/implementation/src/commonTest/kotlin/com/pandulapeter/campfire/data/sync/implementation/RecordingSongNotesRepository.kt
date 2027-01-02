/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.repository.api.SongNotesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Counts what sync tells the private notes about, and the runs they hold their upkeep back for; nothing else of it is sync's to call. */
internal class RecordingSongNotesRepository(private val onLoadIfNeeded: suspend () -> Unit = {}) : SongNotesRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    /** How many [withUpkeepHeld] blocks are running now. */
    var upkeepHolds = 0

    override val notes: Flow<DataState<List<SongNotes>>> = MutableStateFlow(DataState.Idle(emptyList()))

    override suspend fun loadNotesIfNeeded(): List<SongNotes>? {
        onLoadIfNeeded()
        return emptyList()
    }

    override suspend fun rescan() {
        rescanCount++
    }

    override suspend fun refresh(fileNames: Set<String>) {
        refreshed += fileNames
    }

    override suspend fun <T> withUpkeepHeld(block: suspend () -> T): T {
        upkeepHolds++
        try {
            return block()
        } finally {
            upkeepHolds--
        }
    }

    override suspend fun changeNotes(song: NotedSong, text: String, added: List<NewSongNote>, removedIds: Set<String>): SongNotes =
        throw UnsupportedOperationException()

    override suspend fun addPicture(song: NotedSong, text: String, line: Int?, bytes: ByteArray, width: String?): ImageIntake =
        throw UnsupportedOperationException()

    override suspend fun loadPicture(name: String): ByteArray? = throw UnsupportedOperationException()
}
