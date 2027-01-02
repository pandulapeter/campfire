/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.implementation.base.LibraryListRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SetlistLocalSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.Single

@Single
internal class SetlistRepositoryImpl(
    private val setlistLocalSource: SetlistLocalSource,
    private val libraryFileLock: LibraryFileLock,
    private val libraryChanges: LibraryChanges,
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    override val logger: Logger,
) : LibraryListRepository<Setlist>(), SetlistRepository {

    override val setlists = dataState

    override val newerFileNames = setlistLocalSource.newerFileNames

    override fun fileNameOf(item: Setlist) = item.fileName

    /**
     * Held from reading a setlist to having its write in the cache, so that the next change reads what this one
     * wrote. The cache is the one place that is right straight after a write: anything observing [setlists] only
     * catches up a few hops later, and a file write is plenty of time for a second tap to land in between. Every
     * write to a setlist file takes it, the ones that read nothing included, since a save, a move or a deletion
     * crossing a change that is halfway through is how a setlist ends up holding the older of the two, twice in the
     * library, or back after it was deleted. It also covers the creations and the imports, from the storage finding a
     * name free to the file being there under it, so that two of them cannot be given the same one.
     *
     * The lock is waited for cancellably, so a change that has not started yet goes away with its screen, but what
     * runs under it is one [NonCancellable] step ([writing]): the file and the cache change together or not at all.
     * The repository outlives every screen, and a write that reached the disk with its caller cancelled on the way
     * back would leave the cache on the old version, which the next change then builds on and writes over the file.
     *
     * [libraryFileLock] is taken inside it for the same span, since sync writes setlist files too: a download landing
     * between a change reading the file and writing it back would be written over by the version from before it.
     */
    private val writeMutex = Mutex()

    /** The setlists the last reads found with no day of their own, which [writeDays] saves with the one they were given. */
    private val undatedFileNames = MutableStateFlow(emptySet<String>())

    /**
     * Held by [writeDays] from taking the names to its last write, so that a second caller waits for those writes rather
     * than finding nothing left to do: the launch's sync run waits for the first read this way, and then sees the days.
     */
    private val dayWriteMutex = Mutex()

    /**
     * Writes nothing, since it runs under the base read lock that [latest] takes while it holds [writing]'s two: the
     * days are written after it by [writeDays].
     */
    override suspend fun loadDataFromLocalSource() = setlistLocalSource.loadSetlists().let { parsed ->
        val undated = parsed.filterNot { it.isDated }.map { it.setlist.fileName }
        if (undated.isNotEmpty()) undatedFileNames.update { it + undated }
        parsed.map { it.setlist }
    }

    override suspend fun loadSetlistsIfNeeded() = loadDataIfNeeded().also { writeDays() }

    /**
     * Read outside [writing] on purpose: [updateSetlist] reads each file again under both locks before it changes it, so
     * this list only decides which files to ask, and [libraryFileLock] is not reentrant.
     */
    override suspend fun loadSetlistsNaming(songFileName: String): List<Setlist> {
        val onDisk = setlistLocalSource.loadSetlists().map { it.setlist }
        return (onDisk + loadDataIfNeeded().orEmpty())
            .distinctBy { it.fileName }
            .filter { setlist -> setlist.entries.any { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) } }
    }

    override suspend fun rescan() {
        reloadData()
        writeDays()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        if (fileNames.isEmpty()) return
        if (setlists.first().data == null) return rescan()
        // Under the lock every change holds from its write to its cache update, so that a change lands either before
        // these reads, which then see it, or after the list has been updated with them - never between, where the version
        // read here would be put back over it. The lock alone, not writeMutex, which [writing] takes before it.
        libraryFileLock.withLock {
            val reloaded = fileNames.mapNotNull { fileName ->
                logger.recovering(
                    describe = { "Could not read the setlist \"$fileName\": ${it.message}" },
                    fallback = { null },
                ) { setlistLocalSource.loadSetlist(fileName) }
            }
            replaceInCache(fileNames, reloaded)
        }
    }

    override suspend fun createSetlist(
        title: String,
        description: String,
        date: LocalDate,
        isCountdownShown: Boolean,
        entries: List<Setlist.Entry>,
        closingBreaks: List<Setlist.Break>,
    ): Setlist = writing {
        setlistLocalSource.createSetlist(title = title, description = description, date = date, isCountdownShown = isCountdownShown, entries = entries, closingBreaks = closingBreaks).also { created ->
            recentlyDeletedRepository.forgetSetlist(created.fileName)
            putInCache(created)
            libraryChanges.onLibraryChanged()
        }
    }

    override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist) = writing {
        latest(fileName)?.let(transform)?.let { write(it) }
    }

    override suspend fun renameSetlist(
        fileName: String,
        title: String,
        description: String,
        date: LocalDate,
        isCountdownShown: Boolean,
        onBeforeDeletion: suspend (newFileName: String) -> Unit,
    ) = writing {
        latest(fileName)?.let { setlist ->
            val edited = setlist.copy(description = description, date = date, isCountdownShown = isCountdownShown)
            moving { setlistLocalSource.renameSetlist(setlist = edited, title = title, onBeforeDeletion = onBeforeDeletion) }.also { renamed ->
                putInCache(renamed, replacing = fileName)
                libraryChanges.onLibraryChanged()
            }
        }
    }

    override suspend fun parseSetlist(document: String) = setlistLocalSource.parseSetlist(document)

    override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean) = writing {
        setlistLocalSource.importSetlist(setlist, shouldReplace).also { imported ->
            if (!shouldReplace) recentlyDeletedRepository.forgetSetlist(imported.fileName)
            libraryChanges.onLibraryChanged()
        }
    }

    override suspend fun adoptImported(setlists: Collection<Setlist>) {
        if (setlists.isEmpty()) return
        if (this.setlists.first().data == null) return rescan()
        val fileNames = setlists.mapTo(hashSetOf()) { it.fileName }
        // The last write of a name is the file, should an import ever write one twice.
        replaceInCache(fileNames, setlists.associateBy { it.fileName }.values)
    }

    override suspend fun loadSetlistFileSizes() = setlistLocalSource.loadSetlistFileSizes()

    override suspend fun loadSetlistDocument(fileName: String) = setlistLocalSource.loadSetlistDocument(fileName)

    override suspend fun confirmRestored(fileName: String, document: String) = writing {
        (setlistLocalSource.loadSetlistDocument(fileName) == document).also { isThere ->
            if (isThere) {
                setlistLocalSource.noteCreated(fileName)
                libraryChanges.onLibraryChanged()
            }
        }
    }

    override suspend fun deleteSetlist(fileName: String, onBeforeDeletion: suspend (Setlist) -> Unit) = writing {
        latest(fileName)?.let { onBeforeDeletion(it) }
        setlistLocalSource.deleteSetlist(fileName)
        dropFromCache(fileName)
        libraryChanges.onLibraryChanged()
    }

    override suspend fun deleteAllSetlists() = writing {
        val remaining = deleteEach(logger, setlistLocalSource.loadSetlistFileSizes().keys, setlistLocalSource::deleteSetlist)
        keepOnlyInCache(remaining)
        libraryChanges.onLibraryChanged()
        remaining.throwFirstFailure()
    }

    /**
     * Runs [block] under [writeMutex] and then [libraryFileLock], taken cancellably in that order and held until the
     * block has finished whatever happens.
     */
    private suspend fun <T> writing(block: suspend () -> T): T = writeMutex.withLock {
        libraryFileLock.withLock { withContext(NonCancellable) { block() } }
    }

    /**
     * The setlist as its file holds it. Sync writes setlist files without going through this repository, and the cache
     * only catches up at the next rescan: a change built on the cache in between would put the version from before the
     * run back, and the next run would upload it over the edit it had just brought in. A file that cannot be decoded
     * (edited by hand into invalid JSON) falls back on the cache, which is what every change was built on before; one a
     * newer version wrote does not, and is gone to this version, since a change written over it would lose what it holds.
     * Callers hold [writeMutex], so no write of this repository can be halfway to the file.
     */
    private suspend fun latest(fileName: String): Setlist? {
        val cached = loadDataIfNeeded()?.firstOrNull { it.fileName == fileName }
        return logger.recovering(
            describe = { "Could not read the setlist \"$fileName\": ${it.message}" },
            fallback = { cached },
        ) {
            val setlist = try {
                setlistLocalSource.loadSetlist(fileName)
            } catch (_: NewerSetlistException) {
                null
            }
            setlist.also { if (it == null && cached != null) dropFromCache(fileName) }
        }
    }

    /**
     * Saves every setlist a read found undated with the day it was given, from a fresh read under both locks like any
     * other change: the bulk read is minutes old by the end of a large library, and a sync download or an edit of the
     * file landing since is what would be written over. [latest] reads it again and dates *that* content, or leaves a
     * file that got a day meanwhile alone. Announces nothing, so it starts no sync run; the next one carries the day.
     */
    private suspend fun writeDays() = dayWriteMutex.withLock {
        undatedFileNames.getAndUpdate { emptySet() }.forEach { fileName ->
            writing { latest(fileName)?.let { dated -> putInCache(dated) } }
        }
    }

    /** Callers hold [writeMutex]. Returns the setlist as it was written, carrying its file's size. */
    private suspend fun write(setlist: Setlist): Setlist {
        val saved = setlistLocalSource.saveSetlist(setlist)
        putInCache(saved)
        libraryChanges.onLibraryChanged()
        return saved
    }
}
