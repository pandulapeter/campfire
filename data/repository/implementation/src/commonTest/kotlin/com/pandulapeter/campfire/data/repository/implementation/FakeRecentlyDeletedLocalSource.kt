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

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.RecentlyDeletedLocalSource

/** The records in memory, which outlive every repository a test makes over them, as the files outlive a process. */
internal class FakeRecentlyDeletedLocalSource : RecentlyDeletedLocalSource {

    val records = mutableMapOf<String, RecentlyDeleted>()
    val unreadable = mutableMapOf<String, Long>()
    var isUnlistable = false
    var isFull = false
    var isUndeletable = false

    override suspend fun loadRecords(): RecentlyDeletedLocalSource.Records {
        if (isUnlistable) throw LibraryStorageException("The folder cannot be listed.")
        return RecentlyDeletedLocalSource.Records(readable = records.values.toList(), unreadable = unreadable.toMap())
    }

    override suspend fun saveSong(id: String, deletedAt: Long, song: DeletedSong) =
        save(RecentlyDeleted.Song(id = id, deletedAt = deletedAt, title = song.fileName, artist = "", size = 1, song = song, libraryFileNames = libraryFilesNamedBy(song.text)))

    override suspend fun saveSetlist(id: String, deletedAt: Long, setlist: Setlist) =
        save(RecentlyDeleted.Setlist(id = id, deletedAt = deletedAt, size = 1, setlist = setlist))

    private fun <T : RecentlyDeleted> save(record: T): T {
        if (isFull) throw LibraryStorageException("No room.")
        records[record.id] = record
        return record
    }

    override suspend fun deleteRecord(id: String) {
        if (isUndeletable) throw LibraryStorageException("The record cannot be deleted.")
        records -= id
        unreadable -= id
    }
}
