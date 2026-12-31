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
 * library, to sync, and to every other device they are deleted; only [ImageRepository] and a sync run's deletions ask
 * which files they name ([heldFileNames]).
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
     * Keeps [song], whose file is about to go: before it does, so that a process killed in between leaves the song twice
     * rather than nowhere, and so that no prune finds what it names unheld. Never throws for the storage, since a full
     * device must not refuse the deletion that makes room: [RecentlyDeleted.isKept] says whether there is a record, which
     * [keepAgain] tries again. A deletion that then fails takes the entry back with [withdraw].
     *
     * May be called under the library's file lock, which is taken before this repository's own.
     */
    suspend fun addSong(song: DeletedSong): RecentlyDeleted.Song

    /** [addSong] of a setlist. */
    suspend fun addSetlist(setlist: Setlist): RecentlyDeleted.Setlist

    /**
     * Tries again to write the record of [deleted] where there is none, with the room its deletion made on a full device,
     * and answers the entry as it is kept. Does nothing where the entry is gone, restored or deleted meanwhile.
     */
    suspend fun <E : RecentlyDeleted> keepAgain(deleted: E): E

    /** Takes back the entry [id], whose deletion failed. Never throws: a record that stays offers what the library has too. */
    suspend fun withdraw(id: String)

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

    /**
     * [followRename] of a setlist, for the places deleted songs had in it. As with [forgetSetlist], none is left in one that
     * had [newFileName] before. One restored is told of under its old name too,
     * so that it is not taken for another one deleted under that name since.
     */
    suspend fun followSetlist(fileName: String, newFileName: String, restoredId: String? = null)

    /**
     * Takes the places deleted songs had in the library's setlist [fileName], which a sync run took out of the library, as
     * another setlist is made under its name: from under the file lock the new one is written in, before a song can be
     * deleted out of it. Never throws, as [followRename].
     */
    suspend fun forgetSetlist(fileName: String)

    /**
     * `SetlistRepository.updateSetlist` for a setlist that waits to be restored, from inside the [restoring] of a song it
     * held: the first one deleted under [fileName] at or after [deletedSince] that [transform] answers a setlist for, null
     * leaving one alone. A record that cannot be written is right until the process ends.
     *
     * @return The setlist as [transform] left it, null where there is no such setlist.
     */
    suspend fun updateSetlist(fileName: String, deletedSince: Long, transform: (Setlist) -> Setlist?): Setlist?

    /**
     * Changes how the deleted setlists play the library's song [songFileName], by [transform] of its entry in each, or in
     * those of the deletions [ids] alone, and answers the ones changed, as it left them. One deleted before a song of that name
     * was names that song, and is left alone. A record that cannot be written is right until the process ends.
     */
    suspend fun updateEntries(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry): List<RecentlyDeleted.Setlist>

    /**
     * [updateSetlist] for what the deleted songs that [place] names keep of its setlist, the entries around their own places
     * in it, whether that setlist is in the library or waits too; from inside the [restoring] of the song [restoredId], whose
     * place it is. [transform] answers null to leave one alone. They were deleted after the restored one, so only its place
     * says on which side of each it stood.
     */
    suspend fun updatePlaces(place: DeletedSong.Place, restoredId: String, transform: (List<Setlist.Entry>) -> List<Setlist.Entry>?)

    /**
     * Deletes the entry [id] for good, a setlist's with the places songs deleted before it had in it, so that none of them is
     * restored into another setlist that took its name. One that expires needs no such thing, as those songs expired before
     * it. Throws where its record could not be deleted, with the entry still listed.
     */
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
