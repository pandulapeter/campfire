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

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.SongNotesRepository
import com.pandulapeter.campfire.data.repository.implementation.base.LibraryListRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.ImageLocalSource
import com.pandulapeter.campfire.data.source.local.api.ImageShelf
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SongNotesLocalSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.concurrent.Volatile

/**
 * Written as [StyleRepositoryImpl] writes its files: every change holds [writeMutex] and then [libraryFileLock] from reading the
 * document to the cache update, as one [NonCancellable] step.
 *
 * A picture is written before the document that names it, under the same locks, and deleted once no document names it: by the
 * change that took it off, or at the first read of the process, where one was killed in between. Neither that nor a fold goes on
 * inside [withUpkeepHeld].
 */
@Single
internal class SongNotesRepositoryImpl(
    private val songNotesLocalSource: SongNotesLocalSource,
    private val imageLocalSource: ImageLocalSource,
    private val libraryFileLock: LibraryFileLock,
    private val libraryChanges: LibraryChanges,
    private val environment: RepositoryEnvironment,
) : LibraryListRepository<SongNotes>(), SongNotesRepository {

    override val logger = environment.logger

    override val notes = dataState

    private val writeMutex = Mutex()

    /** Set under [writeMutex]; read without it first, so that only the first read of the process waits for its turn. */
    @Volatile
    private var havePicturesBeenTidied = false

    /** How many [withUpkeepHeld] blocks are running: counted before [writeMutex] is waited for, and asked under it. */
    private val upkeepHolds = MutableStateFlow(0)

    /** Whether pictures were to be tidied inside such a block, which the end of the last one then does. Guarded by [writeMutex]. */
    private var isTidyingOwed = false

    override fun fileNameOf(item: SongNotes) = item.fileName

    override suspend fun loadDataFromLocalSource() = songNotesLocalSource.loadAll().readable

    override suspend fun loadNotesIfNeeded(): List<SongNotes>? {
        loadDataIfNeeded() ?: return null
        foldCopies()
        tidyPicturesOnce()
        return currentState.data
    }

    override suspend fun rescan() {
        reloadData()
        foldCopies()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        if (fileNames.isEmpty()) return
        if (notes.first().data == null) return rescan()
        libraryFileLock.withLock {
            val reloaded = fileNames.mapNotNull { fileName ->
                logger.recovering(describe = { "Could not read the notes \"$fileName\": ${it::class.simpleName}" }, fallback = { null }) {
                    songNotesLocalSource.load(fileName)
                }
            }
            replaceInCache(fileNames, reloaded)
        }
        foldCopies()
    }

    override suspend fun <T> withUpkeepHeld(block: suspend () -> T): T {
        upkeepHolds.update { it + 1 }
        try {
            // A fold or a tidying under way ends first, so that the block never sees one half done.
            withContext(NonCancellable) { writeMutex.withLock { } }
            return block()
        } finally {
            if (upkeepHolds.updateAndGet { it - 1 } == 0) {
                withContext(NonCancellable) {
                    foldCopies()
                    // Asked without the library's lock, which another writer may hold for long while nothing is owed.
                    if (writeMutex.withLock { isTidyingOwed }) writing { if (isTidyingOwed) deleteUnnamedPictures() }
                }
            }
        }
    }

    override suspend fun changeNotes(song: NotedSong, text: String, added: List<NewSongNote>, removedIds: Set<String>) = writing {
        val current = currentNotesOf(song)
        if (added.isEmpty() && current.items.none { it.id in removedIds }) return@writing current
        save(current.changed(song = song, text = text, added = added, removedIds = removedIds)).also { changed ->
            if ((current.pictureFileNames - changed.pictureFileNames.toSet()).isNotEmpty()) deleteUnnamedPictures()
        }
    }

    override suspend fun addPicture(song: NotedSong, text: String, line: Int?, bytes: ByteArray, width: String?): ImageIntake {
        val (examined, hash) = withContext(environment.computation) {
            LibraryImages.examine(bytes).let { examined -> examined to if (examined.refusal == null) Sha256.hashToHexYielding(bytes) else "" }
        }
        examined.refusal?.let { return ImageIntake.Refused(it) }
        // The whole hash, so that no other picture can ever hold the name and nothing has to be compared.
        val name = hash + examined.extension
        return writing {
            // Read first: a document that cannot be written to must not leave the picture behind.
            val current = currentNotesOf(song)
            if (!imageLocalSource.holdsContent(ImageShelf.NOTES, name, IncomingContent.Bytes(bytes))) imageLocalSource.writeImage(ImageShelf.NOTES, name, bytes)
            val picture = NewSongNote(line = line, content = SongNote.Content.Picture(fileName = name, width = width))
            save(current.changed(song = song, text = text, added = listOf(picture), removedIds = emptySet()))
            ImageIntake.Accepted(name)
        }
    }

    override suspend fun loadPicture(name: String): ByteArray? =
        logger.recovering(describe = { "Could not read the private picture \"$name\": ${it::class.simpleName}" }, fallback = { null }) {
            imageLocalSource.readImage(ImageShelf.NOTES, name)
        }

    private suspend fun currentNotesOf(song: NotedSong) =
        songNotesLocalSource.load(SongNotes.fileNameFor(song.fileName)) ?: SongNotes.emptyFor(song.fileName)

    private suspend fun save(notes: SongNotes): SongNotes {
        songNotesLocalSource.save(notes)
        putInCache(notes)
        libraryChanges.onLibraryChanged()
        return notes
    }

    /**
     * Puts what sync kept in a numbered copy, as it does for a document changed on two devices, into the document itself, and then
     * empties the copy. A copy whose document cannot be read or would grow too large stays as it is, for a later load, and so does
     * one whose document is not there: it is still to come, or both are on their way out after a Delete library on another device,
     * and a document made of the copy would be in the way of the first and undo the second.
     *
     * **One the document already holds all of is never emptied**, though it looks spent: sync may be about to replace a document
     * nobody changed here with the version the copy was kept beside (two files of one name on Google Drive, a conflict being
     * resolved), and the copy is then the only one left. A document the fold wrote into is a change made here, which sync keeps.
     *
     * In the order of their names, so that every device folding the same copies writes the same bytes. A picture only a copy still
     * showed is left to the next process's [tidyPicturesOnce].
     */
    private suspend fun foldCopies() {
        val listed = currentState.data.orEmpty().associateBy { it.fileName }
        val copies = listed.values.filter { copy -> copy.isCopyToFold && listed[copy.documentFileName].let { it != null && copy.mergedInto(it) != it } }
            .map { it.fileName }.sorted()
        if (copies.isEmpty()) return
        writing {
            if (upkeepHolds.value > 0) return@writing
            copies.forEach { fileName ->
                logger.recovering(describe = { "Could not fold the notes \"$fileName\": ${it::class.simpleName}" }, fallback = {}) { foldCopy(fileName) }
            }
        }
    }

    private suspend fun foldCopy(fileName: String) {
        // The file decides and not the cache: another refresh may have folded it meanwhile.
        val copy = songNotesLocalSource.load(fileName)?.takeIf { it.isCopyToFold } ?: return
        val document = songNotesLocalSource.load(copy.documentFileName) ?: return
        val folded = copy.mergedInto(document)
        if (folded == document) return
        save(folded)
        save(copy.emptied())
        logger.log("Folded the notes \"$fileName\" into the document they are a copy of.")
    }

    private suspend fun tidyPicturesOnce() {
        if (havePicturesBeenTidied) return
        writing {
            if (!havePicturesBeenTidied) {
                havePicturesBeenTidied = true
                deleteUnnamedPictures()
            }
        }
    }

    /**
     * Judged by the documents as the folder holds them, never by the cache, and only where every one of them can be read, and
     * sparing what a later version's members may name ([SongNotes.mayBeNamedUnknown]): a picture exists nowhere else. No document at all means the folder was taken away, since none is ever deleted while the library is not.
     */
    private suspend fun deleteUnnamedPictures() {
        isTidyingOwed = upkeepHolds.value > 0
        if (isTidyingOwed) return
        logger.recovering(describe = { "Could not tidy the private pictures: ${it::class.simpleName}" }, fallback = {}) {
            val stored = imageLocalSource.listImageNames(ImageShelf.NOTES)
            if (stored.isEmpty()) return@recovering
            val documents = songNotesLocalSource.loadAll()
            if (documents.readable.isEmpty() || documents.unreadable.isNotEmpty()) {
                logger.log("Kept ${stored.size} private pictures: not every document of notes could be read.")
                return@recovering
            }
            val named = documents.readable.flatMapTo(hashSetOf()) { it.pictureFileNames }
            stored.filter { name -> name !in named && documents.readable.none { it.mayBeNamedUnknown(name) } }.forEach { imageLocalSource.deleteImage(ImageShelf.NOTES, it) }
        }
    }

    private suspend fun <T> writing(block: suspend () -> T): T = writeMutex.withLock {
        libraryFileLock.withLock { withContext(NonCancellable) { block() } }
    }
}
