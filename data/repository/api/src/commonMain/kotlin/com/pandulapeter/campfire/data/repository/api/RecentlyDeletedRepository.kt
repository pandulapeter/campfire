/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.coroutines.flow.StateFlow

/**
 * The songs and setlists this device deleted, each kept for [KEPT_DAYS] days so that it can be brought back. To the
 * library, to sync, and to every other device they are deleted; only [ImageRepository] asks which files they name.
 */
interface RecentlyDeletedRepository {

    /**
     * What can be brought back, the latest deletion first; null until it has been read. One whose record could not be
     * written is not listed, although [restoring] still finds it for as long as the process lives.
     */
    val entries: StateFlow<List<RecentlyDeleted>?>

    /** Reads the records once, deleting the ones past their [KEPT_DAYS]. A failure is logged, and the next call reads again. */
    suspend fun loadIfNeeded()

    /**
     * Counts [names], which a song about to be deleted names, among [heldFileNames] until [addSong] has that song. Waits
     * for nothing, and has to come before the song leaves the library's list: a prune may follow at once.
     */
    fun holdFiles(names: Set<String>)

    /**
     * Keeps [song], whose file is gone. Never throws for the storage, since the deletion stands, and so does its Undo:
     * [RecentlyDeleted.isKept] says whether more than that is left of it.
     */
    suspend fun addSong(song: DeletedSong): RecentlyDeleted.Song

    /** [addSong] of a setlist. */
    suspend fun addSetlist(setlist: Setlist): RecentlyDeleted.Setlist

    /**
     * Runs [restore], which puts [deleted] back into the library, and lets go of the entry once it returns; one that
     * throws leaves the entry to be restored again. It is given the entry as it is now, since a [followRename] may have
     * changed it after the caller read it. Null, with nothing run, where the entry is gone: restored or deleted
     * meanwhile. One restore or deletion runs at a time, so that two presses never bring a setlist back twice.
     */
    suspend fun <E : RecentlyDeleted, T : Any> restoring(deleted: E, restore: suspend (latest: E) -> T): T?

    /**
     * Makes the entries follow a song from [fileName] to [newFileName]: the setlists deleted with it in them, and the
     * places other deleted songs had beside it. [restoredId] is the deletion that came back under [newFileName], from
     * inside its [restoring]; null for a song of the library that was renamed. Where songs shared the name one after the
     * other, only what named that very song follows. Never throws for the storage: a record that cannot be written is
     * right until the process ends.
     */
    suspend fun followRename(fileName: String, newFileName: String, restoredId: String? = null)

    /** Deletes the entry [id] for good. Throws where its record could not be deleted, with the entry still listed. */
    suspend fun delete(id: String)

    /** [delete] of every entry, the records that cannot be read included; the first failure is thrown once all were tried. */
    suspend fun deleteAll()

    /**
     * The pictures and attachments the entries name, which must be kept for them; null where that is not known, because
     * a record cannot be read, and any file may be one of them.
     */
    suspend fun heldFileNames(): Set<String>?

    companion object {
        const val KEPT_DAYS = 30
    }
}
