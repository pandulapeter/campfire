/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.notes.SongNotes

/**
 * The documents of what the reader put on their songs for themselves, one per song, in `library/notes`. The pictures they show are
 * [ImageLocalSource]'s, on [ImageShelf.NOTES].
 *
 * Nothing here deletes a document: one is emptied, so that the devices still holding its notes learn that they are gone.
 */
interface SongNotesLocalSource {

    /** Every document. One that cannot be read costs itself alone; a folder that cannot be listed throws. */
    suspend fun loadAll(): LoadedNotes

    /**
     * Null where there is no such file. One that is there and cannot be read throws, so that nothing is written over it:
     * `NewerSongNotesException` where a later version wrote it, `LibraryStorageException` or [IllegalArgumentException] otherwise.
     */
    suspend fun load(fileName: String): SongNotes?

    /** Writes [notes] under its own name. One grown past what [load] reads throws `LibraryStorageException`, writing nothing. */
    suspend fun save(notes: SongNotes)

    /** @param unreadable The documents that are there and could not be read, by file name: which pictures they show is unknown. */
    data class LoadedNotes(
        val readable: List<SongNotes>,
        val unreadable: Set<String>,
    )
}
