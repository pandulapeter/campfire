/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.displayTitle
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.source.local.api.SongLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toSong
import com.pandulapeter.campfire.data.source.local.implementation.copyForMove
import com.pandulapeter.campfire.data.source.local.implementation.arrivingCollisionSuffix
import com.pandulapeter.campfire.data.source.local.implementation.isNamed
import com.pandulapeter.campfire.data.source.local.implementation.knownExtension
import com.pandulapeter.campfire.data.source.local.implementation.songFileName
import com.pandulapeter.campfire.data.source.local.implementation.uniqueName
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.BatchRead
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.ScanEntry
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.ScannedFile
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Loading runs on [Dispatchers.Default] rather than on the caller's dispatcher: the file storage moves its reads off
 * the caller's thread, but the parsing that follows each read would otherwise resume wherever the scan was started,
 * which is the main thread, and a few thousand songs parsed there one after another freeze the window.
 */
@Single
internal class SongLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : SongLocalSource {

    /**
     * Reading and parsing every file is the slowest thing the app does at start, so the files are read in parallel,
     * [BATCH_SIZE] of them at a time, with at most one batch being read while the previous one is parsed, so that the
     * storage and the parser do not take turns. The batching is what bounds the concurrency - a library of thousands
     * of songs would otherwise have every one of its files open at once. The list is handed to the caller after the first batch
     * and then each time it has doubled, so that a long scan fills the list as it goes instead of showing nothing until
     * the last file is parsed. Doubling rather than every batch because each hand-over has the whole list filtered and
     * sorted again downstream: once per batch, that is quadratic in the size of the library, and on the web it shares
     * the one thread with the scan; doubling keeps all of it under two full rebuilds.
     *
     * One unreadable file, or one far too large to be a song (put there from outside the app, which is the only way one
     * gets in), must not empty the whole list, so a failure skips that song instead of propagating.
     */
    override suspend fun loadSongs(known: List<Song>, onProgress: (List<Song>) -> Unit): List<Song> = withContext(Dispatchers.Default) {
        if (known.isEmpty()) {
            readSongs(fileStorage.listForScan(StorageDirectory.SONGS).filter { LibraryFiles.isSongFileName(it.name) }, onProgress)
        } else {
            val knownByName = known.associateBy { it.fileName }
            val files = fileStorage.list(StorageDirectory.SONGS).filter { LibraryFiles.isSongFileName(it.name) }
            val (unchanged, changed) = files.partition { file -> knownByName[file.name]?.isReadFrom(file) == true }
            val read = readSongs(changed.map { ScanEntry(name = it.name, info = it) }) {}
            if (read.isEmpty() && unchanged.size == known.size) known else unchanged.map { knownByName.getValue(it.name) } + read
        }
    }

    /** Whether the song was read from the file as it is now. A date of zero is a storage that could not tell. */
    private fun Song.isReadFrom(file: StoredFileInfo) = file.lastModified != 0L && file.lastModified == lastModified && file.size == size

    private suspend fun readSongs(entries: List<ScanEntry>, onProgress: (List<Song>) -> Unit): List<Song> = coroutineScope {
        val songs = mutableListOf<Song>()
        val batches = entries.chunked(BATCH_SIZE)
        var publishedCount = 0
        // One batch read ahead: the storage reads the next files while these are parsed. Both reads are children of
        // this scope, so a cancelled scan cancels the one ahead too.
        var nextRead = batches.firstOrNull()?.let { batch -> async { readBatch(batch) } }
        batches.forEachIndexed { index, batch ->
            val read = checkNotNull(nextRead).await()
            nextRead = batches.getOrNull(index + 1)?.let { next -> async { readBatch(next) } }
            songs += parseBatch(batch, read)
            // The last batch is what the return value already says, and publishing it would only have everything
            // downstream sort and group the same list a second time.
            if (index < batches.lastIndex && songs.size >= publishedCount * 2) {
                publishedCount = songs.size
                onProgress(songs.toList())
            }
        }
        songs
    }

    override suspend fun loadSongFileSizes() = fileStorage.list(StorageDirectory.SONGS)
        .filter { LibraryFiles.isSongFileName(it.name) }
        .associate { it.name to it.size }

    override suspend fun loadSong(fileName: String): Song? = withContext(Dispatchers.Default) {
        fileStorage.info(StorageDirectory.SONGS, fileName)?.readSong()
    }

    override suspend fun loadSongContent(fileName: String) = fileStorage.readText(StorageDirectory.SONGS, fileName)
        ?.let { SongContent(fileName = fileName, text = it) }

    override suspend fun loadSongContents(fileNames: List<String>) =
        fileNames.zip(fileStorage.readTexts(StorageDirectory.SONGS, fileNames)).mapNotNull { (fileName, read) ->
            when (read) {
                is BatchRead.Text -> SongContent(fileName = fileName, text = read.text)
                is BatchRead.Failed -> {
                    logger.log("Could not read the song \"$fileName\": ${read.cause.message}")
                    null
                }
                BatchRead.Missing -> null
            }
        }

    override suspend fun saveSongContent(content: SongContent) = fileStorage.writeText(StorageDirectory.SONGS, content.fileName, content.text)

    override suspend fun createSong(title: String, artist: String, text: String): Song {
        val fileName = fileStorage.uniqueName(StorageDirectory.SONGS, songFileName(title = title, artist = artist))
        fileStorage.writeText(StorageDirectory.SONGS, fileName, text)
        return loadSong(fileName) ?: throw IllegalStateException("The song \"$fileName\" disappeared right after it was written.")
    }

    override fun importFileName(fallbackTitle: String, text: String) = ChordProParser.parseMetadata(text).let {
        // The subtitle is part of the title everywhere else in the app, which is what tells two arrangements of one
        // song apart - and two files that differ only by it would otherwise be a collision rather than two songs.
        songFileName(title = it.displayTitle(fallback = fallbackTitle), artist = it.artists.firstOrNull().orEmpty())
    }

    override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song {
        val name = if (shouldReplace) fileName else fileStorage.uniqueName(StorageDirectory.SONGS, fileName, takenKeys = takenNames)
        fileStorage.writeText(StorageDirectory.SONGS, name, text)
        // What was just written, without asking the storage for it back: the text is the file, and its size is the text's
        // length in UTF-8. Read back, a large import paid a stat, a read and a parse per song on top of the write.
        val file = StoredFileInfo(
            name = name,
            size = text.encodeToByteArray().size.toLong(),
            lastModified = Clock.System.now().toEpochMilliseconds(),
        )
        return withContext(Dispatchers.Default) { file.toSong(ChordProParser.summarize(text), text) }
    }

    override suspend fun copySongToItsName(song: Song): SongCopy? {
        val extension = song.fileName.knownExtension()
        val desired = songFileName(title = song.title, artist = song.filedArtist, extension = extension)
        if (song.fileName.isNamed(desired)) return null
        val text = fileStorage.readText(StorageDirectory.SONGS, song.fileName) ?: return null
        val fileName = fileStorage.uniqueName(StorageDirectory.SONGS, desired, currentName = song.fileName)
        fileStorage.copyForMove(StorageDirectory.SONGS, currentName = song.fileName, newName = fileName) { name ->
            fileStorage.writeText(StorageDirectory.SONGS, name, text)
        }
        // The new file is there by now whatever the read back says, so the answer is where it went: a null here would
        // tell every caller that nothing was written, and the copy would stay behind with nothing following it (or, where
        // the name changed only in case, the setlists, the saved transposition and the open screens on a name that is
        // gone). The text was written unchanged, so the song is the one that was renamed, under the new name - which only
        // a read that failed (a scanner holding the brand new file open) makes the fallback.
        val moved = try {
            loadSong(fileName)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not read the song \"$fileName\" back after the rename: ${exception.message}")
            null
        }
        return SongCopy(song = moved ?: song.copy(fileName = fileName, canUpdateFileName = false), text = text)
    }

    override suspend fun copySongAsOtherVersion(fileName: String): String? {
        val bytes = fileStorage.readBytes(StorageDirectory.SONGS, fileName) ?: return null
        val copyName = fileStorage.uniqueName(StorageDirectory.SONGS, fileName, ::arrivingCollisionSuffix)
        fileStorage.writeBytes(StorageDirectory.SONGS, copyName, bytes)
        return copyName
    }

    override suspend fun noteCreated(fileNames: Collection<String>) = fileStorage.noteCreated(StorageDirectory.SONGS, fileNames)

    override suspend fun deleteSong(fileName: String) = fileStorage.delete(StorageDirectory.SONGS, fileName)

    override suspend fun exists(fileName: String) = fileStorage.exists(StorageDirectory.SONGS, fileName)

    /**
     * One [FileStorage.readScan] call for the whole batch, which on the web is one call into the browser rather than
     * several per file, and which answers each file's size and date with its text rather than after a pass over the
     * whole directory. A file too large to be a song is never read.
     */
    private suspend fun readBatch(batch: List<ScanEntry>) = fileStorage.readScan(StorageDirectory.SONGS, batch, ImportLimits.MAX_TEXT_FILE_SIZE)

    /** A file that could not be read or fails to parse is skipped with a log line, as [readSong] skips it. */
    private suspend fun parseBatch(batch: List<ScanEntry>, read: List<ScannedFile>): List<Song> = coroutineScope {
        batch.zip(read).map { (entry, answer) ->
            async {
                try {
                    when (answer) {
                        is ScannedFile.Text -> answer.info.toSong(ChordProParser.summarize(answer.text), answer.text)
                        is ScannedFile.TooLarge -> {
                            logger.log("Skipped the song \"${entry.name}\": ${answer.info.size} bytes is more than a song file can hold.")
                            null
                        }
                        ScannedFile.Missing -> null
                        is ScannedFile.Failed -> throw answer.cause
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    logger.log("Could not read the song \"${entry.name}\": ${exception.message}")
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun StoredFileInfo.readSong(): Song? = try {
        if (size > ImportLimits.MAX_TEXT_FILE_SIZE) {
            logger.log("Skipped the song \"$name\": $size bytes is more than a song file can hold.")
            null
        } else {
            fileStorage.readText(StorageDirectory.SONGS, name)?.let { text ->
                toSong(ChordProParser.summarize(text), text)
            }
        }
    } catch (exception: CancellationException) {
        // A library scan that was cancelled is not a library of unreadable songs.
        throw exception
    } catch (exception: Exception) {
        logger.log("Could not read the song \"$name\": ${exception.message}")
        null
    }

    private companion object {
        const val BATCH_SIZE = 64
    }
}
