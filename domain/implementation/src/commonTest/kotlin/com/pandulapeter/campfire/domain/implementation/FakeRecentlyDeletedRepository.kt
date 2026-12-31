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

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** The deletions in memory, the ids counted up from `1`. [onWrite] runs before a record is written. */
internal class FakeRecentlyDeletedRepository(private val onWrite: () -> Unit = {}) : RecentlyDeletedRepository {

    override val entries = MutableStateFlow<List<RecentlyDeleted>?>(emptyList())
    private var lastId = 0

    override suspend fun loadIfNeeded() = Unit

    override suspend fun addSong(song: DeletedSong) =
        add(RecentlyDeleted.Song(id = "${++lastId}", deletedAt = lastId.toLong(), title = song.fileName, artist = "", size = 10, song = song, libraryFileNames = libraryFilesNamedBy(song.text)))

    override suspend fun addSetlist(setlist: Setlist) =
        add(RecentlyDeleted.Setlist(id = "${++lastId}", deletedAt = lastId.toLong(), size = 10, setlist = setlist))

    private fun <T : RecentlyDeleted> add(entry: T): T {
        onWrite()
        entries.value = listOf(entry) + entries.value.orEmpty()
        return entry
    }

    override suspend fun <E : RecentlyDeleted> keepAgain(deleted: E): E = deleted

    override suspend fun withdraw(id: String) = delete(id)

    @Suppress("UNCHECKED_CAST")
    override suspend fun <E : RecentlyDeleted, T : Any> restoring(deleted: E, restore: suspend (latest: E) -> T): T? {
        val latest = entries.value.orEmpty().firstOrNull { it.id == deleted.id } as E? ?: return null
        return restore(latest).also { delete(deleted.id) }
    }

    /** Only the setlists and the song coming back, and whichever song had the name: the repository's own tests are about the rest. */
    override suspend fun followRename(fileName: String, newFileName: String, restoredId: String?) {
        entries.value = entries.value.orEmpty().map { entry ->
            fun List<Setlist.Entry>.renamed() = map { if (it.songFileName == fileName) it.copy(songFileName = newFileName) else it }
            when {
                entry is RecentlyDeleted.Setlist -> entry.copy(setlist = entry.setlist.copy(entries = entry.setlist.entries.renamed()))
                entry is RecentlyDeleted.Song && entry.id == restoredId ->
                    entry.copy(song = entry.song.copy(fileName = newFileName, setlists = entry.song.setlists.map { it.copy(entries = it.entries.renamed()) }))
                else -> entry
            }
        }
    }

    /** The library's own by its name alone, as [followSetlist] does. */
    override suspend fun forgetSetlist(fileName: String) {
        entries.value = entries.value.orEmpty().map { entry ->
            if (entry is RecentlyDeleted.Song) entry.copy(song = entry.song.copy(setlists = entry.song.setlists.filter { it.setlistFileName != fileName })) else entry
        }
    }

    /** Whichever setlist had the name, as [followRename] does. */
    override suspend fun followSetlist(fileName: String, newFileName: String, restoredId: String?) {
        val followed = entries.value.orEmpty().map { entry ->
            if (entry !is RecentlyDeleted.Song) return@map entry
            entry.copy(song = entry.song.copy(setlists = entry.song.setlists.map { if (it.setlistFileName == fileName) it.copy(setlistFileName = newFileName, since = lastId + 1L) else it }))
        }
        if (followed == entries.value) return
        onWrite()
        entries.value = followed
    }

    override suspend fun updateSetlist(fileName: String, deletedSince: Long, transform: (Setlist) -> Setlist?): Setlist? {
        val entry = entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().firstOrNull { it.setlist.fileName == fileName && it.deletedAt >= deletedSince }
        val updated = entry?.copy(setlist = transform(entry.setlist) ?: return null) ?: return null
        onWrite()
        entries.value = entries.value.orEmpty().map { if (it.id == updated.id) updated else it }
        return updated.setlist
    }

    override suspend fun updateEntries(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry) = throw UnsupportedOperationException()

    /** The setlist by its name alone, as [followSetlist] does. */
    override suspend fun updatePlaces(place: DeletedSong.Place, restoredId: String, transform: (List<Setlist.Entry>) -> List<Setlist.Entry>?) {
        val updated = entries.value.orEmpty().map { entry ->
            if (entry !is RecentlyDeleted.Song || entry.id == restoredId || place.entries.none { it.songFileName == entry.song.fileName }) return@map entry
            entry.copy(song = entry.song.copy(setlists = entry.song.setlists.map { if (it.setlistFileName == place.setlistFileName) it.copy(entries = transform(it.entries) ?: it.entries) else it }))
        }
        if (updated == entries.value) return
        onWrite()
        entries.value = updated
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.orEmpty().filter { it.id != id }
    }

    override suspend fun deleteAll() {
        entries.value = emptyList()
    }

    override suspend fun heldFileNames() = entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Song>().flatMapTo(mutableSetOf()) { it.libraryFileNames }
}
