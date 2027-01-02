/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.repository.implementation.songNotesRepository
import com.pandulapeter.campfire.data.source.local.api.ImageLocalSource
import com.pandulapeter.campfire.data.source.local.api.ImageShelf
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.SongNotesLocalSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The private notes of one process of a [Device]: the app's own repository over the device's [library], under its [lock], and the
 * observer the app's runs report to, as `SyncRunner` and `SyncLibraryRefresher` use it. A process that is gone ([die]) changes
 * nothing any more, whatever it was in the middle of.
 */
internal class DeviceNotes(private val library: FakeLibraryFileLocalSource, private val lock: LibraryFileLock, logger: Logger) {

    private var isAlive = true

    private val changedFiles = mutableSetOf<SyncKey>()

    private val documents = object : SongNotesLocalSource {

        override suspend fun loadAll(): SongNotesLocalSource.LoadedNotes {
            checkAlive()
            val unreadable = mutableSetOf<String>()
            val readable = library.files.keys.filter { it.kind == LibraryCollections.NOTES }.sortedBy { it.name }.mapNotNull { key ->
                try {
                    load(key.name)
                } catch (_: LibraryStorageException) {
                    unreadable += key.name
                    null
                }
            }
            return SongNotesLocalSource.LoadedNotes(readable, unreadable)
        }

        override suspend fun load(fileName: String): SongNotes? {
            checkAlive()
            return library.readLibraryFile(LibraryCollections.NOTES, fileName)?.let { decodeNotes(fileName, it) }
        }

        override suspend fun save(notes: SongNotes) {
            checkAlive()
            library.writeLibraryFile(LibraryCollections.NOTES, notes.fileName, notes.encoded())
        }
    }

    private val pictures = object : ImageLocalSource {

        override suspend fun readImage(shelf: ImageShelf, name: String): ByteArray? {
            checkAlive()
            return library.readLibraryFile(shelf.collection, name)
        }

        override suspend fun holdsContent(shelf: ImageShelf, name: String, content: IncomingContent) =
            readImage(shelf, name)?.contentEquals((content as IncomingContent.Bytes).bytes) == true

        override suspend fun writeImage(shelf: ImageShelf, name: String, bytes: ByteArray) {
            checkAlive()
            library.writeLibraryFile(shelf.collection, name, bytes)
        }

        override suspend fun listImageNames(shelf: ImageShelf): List<String> {
            checkAlive()
            return library.files.keys.filter { it.kind == shelf.collection }.map { it.name }
        }

        override suspend fun deleteImage(shelf: ImageShelf, name: String) {
            checkAlive()
            library.deleteLibraryFile(shelf.collection, name)
        }

        private val ImageShelf.collection get() = LibraryCollections.NOTE_PICTURES.also { check(this == ImageShelf.NOTES) }

        override suspend fun hasImage(shelf: ImageShelf, name: String) = throw UnsupportedOperationException()
        override suspend fun imageSize(shelf: ImageShelf, name: String) = throw UnsupportedOperationException()
        override suspend fun hashImage(shelf: ImageShelf, name: String) = throw UnsupportedOperationException()
        override suspend fun copyImage(from: ImageShelf, name: String, to: ImageShelf, toName: String) = throw UnsupportedOperationException()
        override suspend fun moveImage(from: ImageShelf, name: String, to: ImageShelf) = throw UnsupportedOperationException()
        override suspend fun readStagedHead(staged: StagedFile, length: Int) = throw UnsupportedOperationException()
        override suspend fun hashStaged(staged: StagedFile) = throw UnsupportedOperationException()
        override suspend fun moveStagedFile(staged: StagedFile, shelf: ImageShelf, name: String) = throw UnsupportedOperationException()
        override suspend fun listImageSizes(shelf: ImageShelf) = throw UnsupportedOperationException()
    }

    val repository = songNotesRepository(
        songNotesLocalSource = documents,
        imageLocalSource = pictures,
        libraryFileLock = lock,
        libraryChanges = LibraryChanges(),
        logger = logger,
        dispatcher = Dispatchers.Unconfined,
    )

    private val observer = LibrarySyncObserver(
        songRepository = RecordingSongRepository(),
        setlistRepository = RecordingSetlistRepository(),
        styleRepository = RecordingStyleRepository(),
        songNotesRepository = repository,
        imageRepository = RecordingImageRepository(),
    )

    private fun checkAlive() {
        if (!isAlive) throw LibraryStorageException("The process is gone.")
    }

    /** The process ends here: what it goes on to do reaches no file. */
    fun die() {
        isAlive = false
    }

    /** [block], a whole run, and the refresh the app ends one with however it went, unless the process went with it. */
    suspend fun <T> duringRun(block: suspend () -> T): T = observer.duringRun {
        try {
            block()
        } catch (throwable: Throwable) {
            if (throwable !is Exception) die()
            throw throwable
        } finally {
            withContext(NonCancellable) { refresh() }
        }
    }

    fun onFileChanged(key: SyncKey) {
        changedFiles += key
    }

    /** What a live refresh reads, and the one after a run: the files the run has changed since the last. */
    suspend fun refresh() {
        val keys = changedFiles.toSet()
        changedFiles.clear()
        if (keys.isNotEmpty() && isAlive) observer.refresh(keys)
    }

    /**
     * What a rename does with a song's notes: into the document of the new name first, with what was removed from them, and then
     * out of the old one, which does not say they were removed. Unless the new one held them all already: then nothing here says
     * to sync that they belong there, and another device's emptied document may be about to replace it, as a fold's copy may.
     */
    suspend fun move(from: String, to: String) {
        lock.withLock {
            val moved = documents.load(SongNotes.fileNameFor(from)) ?: return@withLock
            val target = documents.load(SongNotes.fileNameFor(to)) ?: SongNotes.emptyFor(to)
            val merged = moved.mergedInto(target)
            if (merged == target) return@withLock
            documents.save(merged)
            documents.save(moved.emptied())
        }
        repository.refresh(setOf(SongNotes.fileNameFor(from), SongNotes.fileNameFor(to)))
    }
}

/** A document of private notes as a test's files hold it: any text that names its pictures and comes back as it was. */
internal fun SongNotes.encoded() = Json.encodeToString(
    StoredNotes(
        song = song?.fileName,
        bases = bases,
        items = items.map { item ->
            StoredNotes.Item(
                id = item.id,
                base = item.base,
                line = item.line,
                text = (item.content as? SongNote.Content.Text)?.text,
                picture = (item.content as? SongNote.Content.Picture)?.fileName,
            )
        },
        removed = removed,
    ),
).encodeToByteArray()

internal fun decodeNotes(fileName: String, bytes: ByteArray) = Json.decodeFromString<StoredNotes>(bytes.decodeToString()).let { stored ->
    SongNotes(
        fileName = fileName,
        song = stored.song?.let { NotedSong(fileName = it, title = it, artist = "") },
        bases = stored.bases,
        items = stored.items.map { item ->
            SongNote(
                id = item.id,
                base = item.base,
                line = item.line,
                content = item.picture?.let { SongNote.Content.Picture(fileName = it, width = null) } ?: SongNote.Content.Text(item.text.orEmpty()),
            )
        },
        removed = stored.removed,
    )
}

@Serializable
private class StoredNotes(val song: String?, val bases: Map<String, String>, val items: List<Item>, val removed: List<String>) {

    @Serializable
    class Item(val id: String, val base: String?, val line: Int?, val text: String?, val picture: String?)
}
