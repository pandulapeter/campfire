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
 * since the restore waits for [ImageRepositoryImpl]'s own lock; [records] only around the records, because that same
 * repository asks for [heldFileNames] while holding its lock.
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

    /** The deletions of this process that are not in [entries]: their record could not be written, or the rest not read yet. Guarded by [records]. */
    private val unlisted = mutableMapOf<String, RecentlyDeleted>()

    /** The records that are there and could not be read. Guarded by [records]. */
    private var unreadable = emptySet<String>()

    /** What [holdFiles] was told and no entry names yet, a set per deletion. */
    private val pendingFiles = MutableStateFlow(emptyList<Set<String>>())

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

    override fun holdFiles(names: Set<String>) {
        if (names.isNotEmpty()) pendingFiles.update { it + listOf(names) }
    }

    override suspend fun addSong(song: DeletedSong): RecentlyDeleted.Song {
        val names = libraryFilesNamedBy(song.text)
        return add(
            save = { id, deletedAt -> localSource.saveSong(id = id, deletedAt = deletedAt, song = song) },
            unsaved = { id, deletedAt ->
                RecentlyDeleted.Song(id = id, deletedAt = deletedAt, title = song.fileName, artist = "", size = 0, song = song, libraryFileNames = names, isKept = false)
            },
            // One set of the names, as another deletion still under way may hold the same ones.
            onAdded = { pendingFiles.update { it.minusElement(names) } },
        )
    }

    override suspend fun addSetlist(setlist: Setlist) = add(
        save = { id, deletedAt -> localSource.saveSetlist(id = id, deletedAt = deletedAt, setlist = setlist) },
        unsaved = { id, deletedAt -> RecentlyDeleted.Setlist(id = id, deletedAt = deletedAt, size = 0, setlist = setlist, isKept = false) },
        onAdded = {},
    )

    private suspend fun <T : RecentlyDeleted> add(
        save: suspend (id: String, deletedAt: Long) -> T,
        unsaved: (id: String, deletedAt: Long) -> T,
        onAdded: () -> Unit,
    ): T = withContext(NonCancellable) {
        records.withLock {
            load()
            val id = Uuid.random().toHexString()
            val deletedAt = environment.clock.now().toEpochMilliseconds()
            val entry = environment.logger.recovering(
                describe = { "Could not keep what a deletion deleted past this session: ${it::class.simpleName}" },
                fallback = { unsaved(id, deletedAt) },
            ) { save(id, deletedAt) }
            val listed = _entries.value
            if (entry.isKept && listed != null) _entries.value = listOf(entry) + listed else unlisted[id] = entry
            onAdded()
            entry
        }
    }

    override suspend fun <E : RecentlyDeleted, T : Any> restoring(deleted: E, restore: suspend (latest: E) -> T): T? = restoring.withLock {
        val id = deleted.id

        // An id never changes what kind of deletion it is.
        @Suppress("UNCHECKED_CAST")
        val latest = records.withLock { find(id) } as E? ?: return@withLock null
        val restored = restore(latest)
        withContext(NonCancellable) {
            records.withLock {
                // Back in the library whatever happens here: a record left behind only offers it again at the next launch.
                environment.logger.recovering(describe = { "Could not delete a restored deletion: ${it::class.simpleName}" }, fallback = {}) { localSource.deleteRecord(id) }
                drop(setOf(id))
            }
        }
        restored
    }

    override suspend fun followRename(fileName: String, newFileName: String, restoredId: String?) = withContext(NonCancellable) {
        records.withLock {
            load()
            val renamed = (_entries.value.orEmpty() + unlisted.values).followingRename(fileName, newFileName, restoredId).map { save(it) }.associateBy { it.id }
            unlisted += renamed.filterKeys { it in unlisted }
            _entries.update { listed -> listed?.map { renamed[it.id] ?: it } }
        }
    }

    /** Writes [entry] over its record, where it has one. Must be called under [records]. */
    private suspend fun save(entry: RecentlyDeleted): RecentlyDeleted = if (!entry.isKept) {
        entry
    } else {
        environment.logger.recovering(describe = { "Could not make a deletion follow a renamed song: ${it::class.simpleName}" }, fallback = { entry }) {
            when (entry) {
                is RecentlyDeleted.Song -> localSource.saveSong(id = entry.id, deletedAt = entry.deletedAt, song = entry.song)
                is RecentlyDeleted.Setlist -> localSource.saveSetlist(id = entry.id, deletedAt = entry.deletedAt, setlist = entry.setlist)
            }
        }
    }

    override suspend fun delete(id: String) = deleting {
        localSource.deleteRecord(id)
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
        val names = pendingFiles.value.flatMapTo(mutableSetOf()) { it }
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
