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
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.RecentlyDeletedLocalSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Two locks, taken in this order: [restoring] is held for as long as a restore takes, which may be an import's length,
 * since the restore waits for [ImageRepositoryImpl]'s own lock and the library's file lock; [records] only around the
 * records, because that same repository asks for [heldFileNames] while holding its lock, and a deletion adds its entry
 * while holding the library's.
 */
@OptIn(ExperimentalTime::class, ExperimentalUuidApi::class)
@Single
internal class RecentlyDeletedRepositoryImpl(
    private val localSource: RecentlyDeletedLocalSource,
    private val environment: RepositoryEnvironment,
) : RecentlyDeletedRepository {

    private val restoring = Mutex()
    private val records = Mutex()
    private val _entries = MutableStateFlow<List<RecentlyDeleted>?>(null)
    override val entries = _entries.asStateFlow()

    /**
     * The deletions of this process that are not in [entries]: their record could not be written, or the rest not read
     * yet. Guarded by [records].
     */
    private val unlisted = mutableMapOf<String, RecentlyDeleted>()

    /** The records that are there and could not be read. Guarded by [records]. */
    private var unreadable = emptySet<String>()

    override suspend fun loadIfNeeded() = records.withLock { load() }

    /** Must be called under [records]. */
    private suspend fun load() {
        if (_entries.value != null) return
        environment.logger.recovering(describe = { "Could not read what was deleted recently: ${it::class.simpleName}" }, fallback = {}) {
            val found = localSource.loadRecords()
            val oldest = environment.clock.now().toEpochMilliseconds() - RecentlyDeletedRepository.KEPT_DAYS.days.inWholeMilliseconds
            val (expired, kept) = found.readable.partition { it.deletedAt <= oldest }
            // One that cannot be read says nothing of when it was made, so its file's date does, where there is one.
            val expiredUnreadable = found.unreadable.filterValues { it in 1..oldest }.keys
            (expired.map { it.id } + expiredUnreadable).forEach { id ->
                environment.logger.recovering(describe = { "Could not delete an expired deletion: ${it::class.simpleName}" }, fallback = {}) { localSource.deleteRecord(id) }
            }
            unreadable = found.unreadable.keys - expiredUnreadable
            unlisted -= kept.mapTo(mutableSetOf()) { it.id }
            _entries.value = kept.sortedByDescending { it.deletedAt }
        }
    }

    override suspend fun addSong(song: DeletedSong) = add { id, deletedAt ->
        RecentlyDeleted.Song(
            id = id,
            deletedAt = deletedAt,
            title = song.fileName,
            artist = "",
            size = 0,
            song = song,
            libraryFileNames = libraryFilesNamedBy(song.text) + song.unsavedTexts.flatMap { libraryFilesNamedBy(it.text) },
            isKept = false,
        )
    }

    override suspend fun addSetlist(setlist: Setlist) =
        add { id, deletedAt -> RecentlyDeleted.Setlist(id = id, deletedAt = deletedAt, size = 0, setlist = setlist, isKept = false) }

    private suspend fun <E : RecentlyDeleted> add(unsaved: (id: String, deletedAt: Long) -> E): E = withContext(NonCancellable) {
        records.withLock {
            load()
            keep(unsaved(Uuid.random().toHexString(), environment.clock.now().toEpochMilliseconds()))
        }
    }

    override suspend fun <E : RecentlyDeleted> keepAgain(deleted: E): E = withContext(NonCancellable) {
        records.withLock { if (deleted.isKept || find(deleted.id) == null) deleted else keep(deleted) }
    }

    /** Writes the record of [entry] and has it listed, or keeps it for this process alone. Must be called under [records]. */
    private suspend fun <E : RecentlyDeleted> keep(entry: E): E {
        val kept = write(entry) { "Could not keep what a deletion deleted past this session: ${it::class.simpleName}" }
        val listed = _entries.value
        if (kept.isKept && listed != null) {
            unlisted -= kept.id
            _entries.value = (listOf(kept) + listed.filter { it.id != kept.id }).sortedByDescending { it.deletedAt }
        } else {
            unlisted[kept.id] = kept
        }
        return kept
    }

    override suspend fun withdraw(id: String) = withContext(NonCancellable) {
        records.withLock { letGo(id) { "Could not delete the record of a deletion that failed: ${it::class.simpleName}" } }
    }

    /**
     * Drops the entry whatever becomes of its record: one left behind only offers it again at the next launch. Must be
     * called under [records].
     */
    private suspend fun letGo(id: String, describe: (Exception) -> String) {
        environment.logger.recovering(describe = describe, fallback = {}) { localSource.deleteRecord(id) }
        drop(setOf(id))
    }

    override suspend fun <E : RecentlyDeleted, T : Any> restoring(deleted: E, restore: suspend (latest: E) -> T): T? = restoring.withLock {
        val id = deleted.id

        // An id never changes what kind of deletion it is.
        @Suppress("UNCHECKED_CAST")
        val latest = records.withLock { find(id) } as E? ?: return@withLock null
        val restored = restore(latest)
        withContext(NonCancellable) {
            records.withLock { letGo(id) { "Could not delete a restored deletion: ${it::class.simpleName}" } }
        }
        restored
    }

    override suspend fun followRename(fileName: String, newFileName: String, restoredId: String?) = withContext(NonCancellable) {
        records.withLock {
            load()
            replace((_entries.value.orEmpty() + unlisted.values).followingRename(fileName, newFileName, restoredId)) {
                "Could not make a deletion follow a renamed song: ${it::class.simpleName}"
            }
        }
    }

    override suspend fun followSetlist(fileName: String, newFileName: String, restoredId: String?) = withContext(NonCancellable) {
        records.withLock {
            load()
            moveSetlist(fileName, newFileName, deletionId = restoredId)
        }
    }

    override suspend fun forgetSetlist(fileName: String) = withContext(NonCancellable) {
        records.withLock {
            load()
            moveSetlist(fileName, newFileName = null, deletionId = null)
        }
    }

    /** Has the places of the deleted songs follow a setlist, see [followingSetlist]. Must be called under [records]. */
    private suspend fun moveSetlist(fileName: String, newFileName: String?, deletionId: String?) {
        val now = environment.clock.now().toEpochMilliseconds()
        replace((_entries.value.orEmpty() + unlisted.values).followingSetlist(fileName, newFileName, deletionId, now)) {
            "Could not make a deletion follow a setlist: ${it::class.simpleName}"
        }
    }

    override suspend fun updateSetlist(fileName: String, deletedSince: Long, transform: (Setlist) -> Setlist?): Setlist? = withContext(NonCancellable) {
        records.withLock {
            load()
            val updated = (_entries.value.orEmpty() + unlisted.values)
                .filterIsInstance<RecentlyDeleted.Setlist>()
                .filter { it.deletedAt >= deletedSince && LibraryFiles.isSameLibraryName(it.setlist.fileName, fileName) }
                .sortedBy { it.deletedAt }
                .firstNotNullOfOrNull { entry -> transform(entry.setlist)?.let { entry.copy(setlist = it) } }
                ?: return@withLock null
            replace(listOf(updated)) { "Could not put a restored song back into a deleted setlist: ${it::class.simpleName}" }
            updated.setlist
        }
    }

    override suspend fun updateEntries(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry) = withContext(NonCancellable) {
        records.withLock {
            load()
            val changed = (_entries.value.orEmpty() + unlisted.values).withEntriesUpdated(songFileName, ids, transform)
            replace(changed) { "Could not make a deletion follow a change of a song: ${it::class.simpleName}" }
            changed
        }
    }

    override suspend fun updatePlaces(
        place: DeletedSong.Place,
        restoredId: String,
        transform: (List<Setlist.Entry>) -> List<Setlist.Entry>?,
    ) = withContext(NonCancellable) {
        records.withLock {
            load()
            replace((_entries.value.orEmpty() + unlisted.values).withPlacesUpdated(place, restoredId, transform)) {
                "Could not put a restored song beside a deleted one: ${it::class.simpleName}"
            }
        }
    }

    /** Puts [changed] in the place of the entries with their ids, in the records there are too. Must be called under [records]. */
    private suspend fun replace(changed: List<RecentlyDeleted>, describe: (Exception) -> String) {
        val replaced = changed.map { if (it.isKept) write(it, describe) else it }.associateBy { it.id }
        unlisted += replaced.filterKeys { it in unlisted }
        _entries.update { listed -> listed?.map { replaced[it.id] ?: it } }
    }

    /** Writes [entry] as its record and answers it as that reads, or [entry] itself where that fails. Must be called under [records]. */
    @Suppress("UNCHECKED_CAST")
    private suspend fun <E : RecentlyDeleted> write(entry: E, describe: (Exception) -> String): E =
        environment.logger.recovering(describe = describe, fallback = { entry }) {
            when (entry) {
                is RecentlyDeleted.Song -> localSource.saveSong(id = entry.id, deletedAt = entry.deletedAt, song = entry.song)
                is RecentlyDeleted.Setlist -> localSource.saveSetlist(id = entry.id, deletedAt = entry.deletedAt, setlist = entry.setlist)
            } as E
        }

    override suspend fun delete(id: String) = deleting {
        val deleted = find(id)
        localSource.deleteRecord(id)
        // While it is still among the entries, which tell the places in it from those in others that had its name.
        if (deleted is RecentlyDeleted.Setlist) moveSetlist(deleted.setlist.fileName, newFileName = null, deletionId = id)
        drop(setOf(id))
    }

    override suspend fun deleteAll() = deleting {
        // Read again rather than from memory, so that a folder that could not be read before is not taken for an empty one.
        val found = localSource.loadRecords()
        val ids = found.readable.map { it.id } + found.unreadable.keys
        val remaining = deleteEach(environment.logger, ids, localSource::deleteRecord)
        drop((ids + unlisted.keys).filterNotTo(mutableSetOf()) { it in remaining })
        remaining.throwFirstFailure()
    }

    private suspend fun deleting(block: suspend () -> Unit) = withContext(NonCancellable) {
        restoring.withLock { records.withLock { block() } }
    }

    override suspend fun heldFileNames(): Set<String>? = records.withLock {
        load()
        val listed = _entries.value
        if (listed == null || unreadable.isNotEmpty()) return@withLock null
        val names = mutableSetOf<String>()
        (listed + unlisted.values).forEach { if (it is RecentlyDeleted.Song) names += it.libraryFileNames }
        names
    }

    /** Must be called under [records]. */
    private suspend fun find(id: String): RecentlyDeleted? {
        load()
        return unlisted[id] ?: _entries.value.orEmpty().firstOrNull { it.id == id }
    }

    /** Must be called under [records]. */
    private fun drop(ids: Set<String>) {
        unlisted -= ids
        unreadable = unreadable - ids
        _entries.update { listed -> listed?.filter { it.id !in ids } }
    }
}
