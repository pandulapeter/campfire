/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * What this device deleted and can bring back, a record per deletion in a folder of its own beside the library. Never
 * exported, synced, or backed up: another device knows nothing of a deletion but that the file is gone.
 */
interface RecentlyDeletedLocalSource {

    /**
     * Every record. One that cannot be read is its own answer, never the others'; a folder that cannot be listed throws.
     * One whose write was cut off is deleted: the file it was to keep had not gone yet.
     */
    suspend fun loadRecords(): Records

    /** Writes the record [id] and answers it as [loadRecords] would read it back. */
    suspend fun saveSong(id: String, deletedAt: Long, song: DeletedSong): RecentlyDeleted.Song

    /** [saveSong] of a setlist. */
    suspend fun saveSetlist(id: String, deletedAt: Long, setlist: Setlist): RecentlyDeleted.Setlist

    /** Does nothing where there is no such record. */
    suspend fun deleteRecord(id: String)

    /**
     * @param unreadable The records that are there and cannot be read (damaged, or written by a later version), by id, with
     *   the moment each was written, 0 where the platform cannot tell. What they name is unknown, so whoever deletes files
     *   no record names has to stop at one.
     */
    data class Records(
        val readable: List<RecentlyDeleted>,
        val unreadable: Map<String, Long>,
    )
}
