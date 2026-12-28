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

import com.pandulapeter.campfire.data.model.song.EditedSongs
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.implementation.base.LibraryListRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SongLocalSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

@Single
internal class SongRepositoryImpl(
    private val songLocalSource: SongLocalSource,
    private val songContentRepository: SongContentRepository,
    private val libraryFileLock: LibraryFileLock,
    private val libraryChanges: LibraryChanges,
    override val logger: Logger,
) : LibraryListRepository<Song>(), SongRepository {

    override val songs = dataState

    override fun fileNameOf(item: Song) = item.fileName

    /**
     * Held by everything that asks the storage for a free name and then writes under it. The two are separate trips
     * to the file system with a suspension between them, and a second asker getting in there is given the same name:
     * one file, written twice, and listed twice.
     */
    private val nameMutex = Mutex()

    /** The scan hands its batches straight on, so the song list fills up while the rest of the library is read. */
    override suspend fun loadDataFromLocalSource() = songLocalSource.loadSongs(known = currentState.data.orEmpty(), onProgress = ::publishPartialData)

    override suspend fun loadSongsIfNeeded() = loadDataIfNeeded()

    override suspend fun loadSongFileSizes() = songLocalSource.loadSongFileSizes()

    override suspend fun rescan() {
        songContentRepository.invalidate()
        reloadData()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        if (fileNames.isEmpty()) return
        if (songs.first().data == null) return rescan()
        // Under the lock every write holds from its write to its cache update, so that a save or a deletion lands either
        // before these reads, which then see it, or after the list has been updated with them - never between, where the
        // version read here would be put back over it.
        reloadIntoCache(fileNames)
    }

    /** Reads [fileNames] again and puts them in the list under [libraryFileLock], see [refresh]. */
    private suspend fun reloadIntoCache(fileNames: Set<String>) = libraryFileLock.withLock {
        val reloaded = fileNames.chunked(REFRESH_BATCH_SIZE).flatMap { batch ->
            coroutineScope { batch.map { fileName -> async { loadSongOrNull(fileName) } }.awaitAll() }
        }.filterNotNull()
        songContentRepository.invalidate(fileNames)
        replaceInCache(fileNames, reloaded)
    }

    private suspend fun loadSongOrNull(fileName: String) = logger.recovering(
        describe = { "Could not read the song \"$fileName\": ${it.message}" },
        fallback = { null },
    ) { songLocalSource.loadSong(fileName) }

    /**
     * Only the changed file is re-read: parsing the whole library again to pick up one edited title would make every
     * save in the editor cost a full rescan.
     *
     * Every change here writes the file and updates the list as one [NonCancellable] step, entered once the change has
     * begun (its locks taken, its guard passed): the repository outlives the screen that asked, and a write that
     * reached the disk with its caller cancelled on the way back would leave the list, and the next change built on
     * it, on the old version. Each of them holds [libraryFileLock] from its guard to its write, so that a sync run
     * never writes the file in between.
     */
    override suspend fun saveSong(content: SongContent, expectedText: String): Boolean = libraryFileLock.withLock {
        if (songLocalSource.loadSongContent(content.fileName)?.text != expectedText) {
            // The cached text is what the refused change was built on, so it goes too: the caller's next read has to
            // reach the file rather than hand the same stale text back.
            songContentRepository.invalidate(content.fileName)
            false
        } else {
            withContext(NonCancellable) {
                songLocalSource.saveSongContent(content)
                listWritten(content.fileName)
            }
            libraryChanges.onLibraryChanged()
            true
        }
    }

    /** Reads the file just written back into the list, under the caller's [libraryFileLock]. */
    private suspend fun listWritten(fileName: String) {
        songContentRepository.invalidate(fileName)
        songLocalSource.loadSong(fileName)?.let { putInCache(it) }
    }

    override suspend fun saveEditedSong(content: SongContent, startingTextHash: String?): String? = libraryFileLock.withLock {
        val otherText = startingTextHash?.let { songLocalSource.loadSongContent(content.fileName)?.text }
            ?.takeUnless { held -> songTextHash(held).let { it == startingTextHash || it == songTextHash(content.text) } }
        withContext(NonCancellable) {
            // The copy before the file, so that a process that ends between the two has lost neither version.
            val copyName = if (otherText == null) null else songLocalSource.copySongAsOtherVersion(content.fileName)
            try {
                songLocalSource.saveSongContent(content)
            } catch (exception: Exception) {
                if (copyName != null) discardCopy(copyName = copyName, fileName = content.fileName, otherText = otherText)
                throw exception
            }
            copyName?.let { loadSongOrNull(it) }?.let { putInCache(it) }
            listWritten(content.fileName)
            libraryChanges.onLibraryChanged()
            copyName
        }
    }

    /** Takes back the copy of a save that failed, or each further try would leave one more, but only while the file holds it too. */
    private suspend fun discardCopy(copyName: String, fileName: String, otherText: String?) = logger.recovering(
        describe = { "Could not remove the unused copy \"$copyName\": ${it.message}" },
        fallback = {},
    ) {
        if (songLocalSource.loadSongContent(fileName)?.text == otherText) songLocalSource.deleteSong(copyName)
    }

    override suspend fun editSongs(fileNames: Collection<String>, edit: (text: String) -> String): EditedSongs {
        val changed = mutableSetOf<String>()
        val failed = mutableListOf<String>()
        try {
            fileNames.distinct().forEach { fileName ->
                val isEdited = libraryFileLock.withLock {
                    logger.recovering(
                        describe = { "Could not edit the song \"$fileName\": ${it.message}" },
                        fallback = { false },
                    ) {
                        val text = songLocalSource.loadSongContent(fileName)?.text
                        if (text == null) {
                            false
                        } else {
                            val edited = edit(text)
                            if (edited != text) {
                                withContext(NonCancellable) {
                                    songLocalSource.saveSongContent(SongContent(fileName = fileName, text = edited))
                                    changed += fileName
                                }
                            }
                            true
                        }
                    }
                }
                if (!isEdited) failed += fileName
            }
        } finally {
            // Whatever was written is announced, a run cut short included, since those files have changed on disk. They
            // are read again here, under the lock, rather than as each was written: the lock is let go between files, and
            // a save, deletion, or rename of one already written would otherwise be undone by the version read then.
            if (changed.isNotEmpty()) {
                withContext(NonCancellable) {
                    reloadIntoCache(changed)
                    libraryChanges.onLibraryChanged()
                }
            }
        }
        return EditedSongs(changedFileNames = changed, failedFileNames = failed)
    }

    override suspend fun createSong(title: String, artist: String, text: String): Song = naming {
        songLocalSource.createSong(title = title, artist = artist, text = text).also { song ->
            // Replaced rather than appended, like every other change to the list: the file name is what the lists key
            // their rows by, so a name that is in the cache already - a file deleted behind the app's back whose name
            // has just been given out again - must not end up in it twice.
            putInCache(song)
            libraryChanges.onLibraryChanged()
        }
    }

    override fun importFileName(fallbackTitle: String, text: String) = songLocalSource.importFileName(fallbackTitle, text)

    override suspend fun noteImporting(fileNames: Collection<String>) = libraryFileLock.withLock { songLocalSource.noteCreated(fileNames) }

    override suspend fun confirmRestored(fileName: String, text: String) = libraryFileLock.withLock {
        (songLocalSource.loadSongContent(fileName)?.text == text).also { isThere -> if (isThere) songLocalSource.noteCreated(listOf(fileName)) }
    }.also { isThere -> if (isThere) libraryChanges.onLibraryChanged() }

    override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?) = nameMutex.withLock {
        libraryFileLock.withLock {
            songLocalSource.importSong(fileName = fileName, text = text, shouldReplace = shouldReplace, takenNames = takenNames)
        }
    }.also { libraryChanges.onLibraryChanged() }

    override suspend fun adoptImported(songs: Collection<Song>) {
        if (songs.isEmpty()) return
        if (this.songs.first().data == null) return rescan()
        val fileNames = songs.mapTo(hashSetOf()) { it.fileName }
        songContentRepository.invalidate(fileNames)
        // The last write of a name is the file, should an import ever write one twice.
        replaceInCache(fileNames, songs.associateBy { it.fileName }.values)
    }

    override suspend fun copySongToItsName(song: Song): SongCopy? = naming { songLocalSource.copySongToItsName(song) }

    override suspend fun finishSongRename(fileName: String, copy: SongCopy, shouldKeepOldFile: Boolean) = libraryFileLock.withLock {
        withContext(NonCancellable) {
            val renamed = copy.song
            // A name differing only in case or Unicode form is the same file on most file systems, moved whole by the copy.
            var isOldFileGone = LibraryFiles.isSameLibraryName(fileName, renamed.fileName)
            try {
                if (!isOldFileGone && carryLaterEdit(fileName, copy) && !shouldKeepOldFile) {
                    songLocalSource.deleteSong(fileName)
                    isOldFileGone = true
                }
            } finally {
                songContentRepository.invalidate(setOf(fileName, renamed.fileName))
                putInCache(loadSongOrNull(renamed.fileName) ?: renamed, replacing = fileName.takeIf { isOldFileGone })
                libraryChanges.onLibraryChanged()
            }
        }
    }

    /**
     * Writes what reached the old file of a rename after its text was copied (a sync download, a save) under the new name
     * too, which every reference follows by now, and answers whether the old file holds nothing the new one lacks. It does
     * where it cannot be read, and where the new file is gone or was changed as well, whose own change the edit would replace.
     */
    private suspend fun carryLaterEdit(fileName: String, copy: SongCopy): Boolean {
        val text = logger.recovering(
            describe = { "Could not read the song \"$fileName\" before deleting it, so it stays: ${it.message}" },
            fallback = { return false },
        ) { songLocalSource.loadSongContent(fileName)?.text }
        val newFileName = copy.song.fileName
        val newText = songLocalSource.loadSongContent(newFileName)?.text
        return when {
            text == null || text == newText -> true
            newText == null -> {
                logger.log("The renamed song \"$fileName\" is gone under its new name, so the old file stays.")
                false
            }

            text == copy.text -> true
            newText == copy.text -> {
                songLocalSource.saveSongContent(SongContent(fileName = newFileName, text = text))
                logger.log("The song \"$fileName\" was changed while it was renamed, and the change follows it.")
                true
            }

            else -> {
                logger.log("Both files of the renamed song \"$fileName\" were changed meanwhile, so both stay.")
                false
            }
        }
    }

    override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) = libraryFileLock.withLock {
        withContext(NonCancellable) {
            val text = logger.recovering(
                describe = { "Could not read the song \"$fileName\" before deleting it: ${it.message}" },
                fallback = { null },
            ) { songLocalSource.loadSongContent(fileName)?.text }
            text?.let { onBeforeDeletion(it) }
            songLocalSource.deleteSong(fileName)
            songContentRepository.invalidate(fileName)
            dropFromCache(fileName)
            libraryChanges.onLibraryChanged()
        }
    }

    override suspend fun deleteAllSongs() = libraryFileLock.withLock {
        withContext(NonCancellable) {
            val remaining = deleteEach(logger, songLocalSource.loadSongFileSizes().keys, songLocalSource::deleteSong)
            songContentRepository.invalidate()
            keepOnlyInCache(remaining)
            libraryChanges.onLibraryChanged()
            remaining.throwFirstFailure()
        }
    }

    /**
     * Runs [block] under [nameMutex] and then [libraryFileLock], taken cancellably in that order and held until the
     * block has finished whatever happens.
     */
    private suspend fun <T> naming(block: suspend () -> T): T = nameMutex.withLock {
        libraryFileLock.withLock { withContext(NonCancellable) { block() } }
    }

    private companion object {
        /** The scan's batch size, for the same reason: a first sync can hand over thousands of files at once. */
        const val REFRESH_BATCH_SIZE = 64
    }
}
