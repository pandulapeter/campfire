/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** The deletions in memory, the ids counted up from `1`. */
internal class FakeRecentlyDeletedRepository : RecentlyDeletedRepository {

    override val entries = MutableStateFlow<List<RecentlyDeleted>?>(emptyList())
    val heldFiles = mutableSetOf<String>()
    private var lastId = 0

    override suspend fun loadIfNeeded() = Unit

    override fun holdFiles(names: Set<String>) {
        heldFiles += names
    }

    override suspend fun addSong(song: DeletedSong) =
        add(RecentlyDeleted.Song(id = "${++lastId}", deletedAt = lastId.toLong(), title = song.fileName, artist = "", size = 10, song = song))

    override suspend fun addSetlist(setlist: Setlist) =
        add(RecentlyDeleted.Setlist(id = "${++lastId}", deletedAt = lastId.toLong(), size = 10, setlist = setlist))

    private fun <T : RecentlyDeleted> add(entry: T) = entry.also { entries.value = listOf(it) + entries.value.orEmpty() }

    override suspend fun <T : Any> restoring(id: String, restore: suspend () -> T): T? {
        if (entries.value.orEmpty().none { it.id == id }) return null
        return restore().also { delete(id) }
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.orEmpty().filter { it.id != id }
    }

    override suspend fun deleteAll() {
        entries.value = emptyList()
    }

    override suspend fun heldFileNames() = heldFiles.toSet()
}
