/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import kotlinx.coroutines.flow.StateFlow

/** Says which files the deletions name, [heldFileNames]; nothing else of it is sync's to call. */
internal class FakeRecentlyDeletedRepository(private val heldFileNames: Set<String>? = emptySet()) : RecentlyDeletedRepository {

    override val entries: StateFlow<List<RecentlyDeleted>?> get() = throw UnsupportedOperationException()

    override suspend fun loadIfNeeded() = throw UnsupportedOperationException()

    override suspend fun addSong(song: DeletedSong) = throw UnsupportedOperationException()

    override suspend fun addSetlist(setlist: Setlist) = throw UnsupportedOperationException()

    override suspend fun <E : RecentlyDeleted> keepAgain(deleted: E): E = throw UnsupportedOperationException()

    override suspend fun withdraw(id: String) = throw UnsupportedOperationException()

    override suspend fun <E : RecentlyDeleted, T : Any> restoring(deleted: E, restore: suspend (latest: E) -> T): T? = throw UnsupportedOperationException()

    override suspend fun followRename(fileName: String, newFileName: String, restoredId: String?) = throw UnsupportedOperationException()

    override suspend fun followSetlist(fileName: String, newFileName: String, restoredId: String?) = throw UnsupportedOperationException()

    override suspend fun forgetSetlist(fileName: String) = throw UnsupportedOperationException()

    override suspend fun updateSetlist(fileName: String, deletedSince: Long, transform: (Setlist) -> Setlist?) = throw UnsupportedOperationException()

    override suspend fun updateEntries(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry) = throw UnsupportedOperationException()

    override suspend fun updatePlaces(place: DeletedSong.Place, restoredId: String, transform: (List<Setlist.Entry>) -> List<Setlist.Entry>?) =
        throw UnsupportedOperationException()

    override suspend fun delete(id: String) = throw UnsupportedOperationException()

    override suspend fun deleteAll() = throw UnsupportedOperationException()

    override suspend fun heldFileNames() = heldFileNames
}
