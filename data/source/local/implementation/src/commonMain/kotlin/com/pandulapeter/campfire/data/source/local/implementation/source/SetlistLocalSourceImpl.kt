/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.SetlistLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.mapper.isDated
import com.pandulapeter.campfire.data.source.local.implementation.mapper.respelled
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.moveFile
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.isNamed
import com.pandulapeter.campfire.data.source.local.implementation.setlistFileName
import com.pandulapeter.campfire.data.source.local.implementation.uniqueName
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.BatchRead
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.koin.core.annotation.Single
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Setlists are decoded on [Dispatchers.Default] for the reason the songs are parsed there (see [SongLocalSourceImpl]). */
@Single
internal class SetlistLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : SetlistLocalSource {

    private val _newerFileNames = MutableStateFlow(emptySet<String>())
    override val newerFileNames = _newerFileNames.asStateFlow()

    override suspend fun loadSetlists(): List<ParsedSetlist> = withContext(Dispatchers.Default) {
        val files = fileStorage.list(StorageDirectory.SETLISTS)
            .filter { LibraryFiles.isSetlistFileName(it.name) }
            .filter { file ->
                (file.size <= ImportLimits.MAX_TEXT_FILE_SIZE).also { isReadable ->
                    // Nothing the app writes is that large, so it was put there from outside, and reading it whole is
                    // what would take the app down.
                    if (!isReadable) logger.log("Skipped the setlist \"${file.name}\": ${file.size} bytes is more than a setlist can hold.")
                }
            }
        val newerFileNames = mutableSetOf<String>()
        // Setlists are few, so they are read in one batch rather than in the song scan's bounded ones.
        files.zip(fileStorage.readTexts(StorageDirectory.SETLISTS, files.map { it.name })).mapNotNull { (file, answer) ->
            try {
                when (answer) {
                    is BatchRead.Text -> SetlistDocumentFormat.decode(answer.text).let { document ->
                        ParsedSetlist(setlist = document.toListedModel(file.name, size = file.size), isDated = document.isDated)
                    }
                    BatchRead.Missing -> null
                    is BatchRead.Failed -> throw answer.cause
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: NewerSetlistException) {
                newerFileNames += file.name
                logger.log("Left the setlist \"${file.name}\" alone: ${exception.message}")
                null
            } catch (exception: Exception) {
                // Left on disk rather than deleted: a setlist the user hand-edited into invalid JSON is theirs to fix.
                logger.log("Could not read the setlist \"${file.name}\": ${exception.message}")
                null
            }
        }.also { _newerFileNames.value = newerFileNames }
    }

    override suspend fun loadSetlist(fileName: String): Setlist? = withContext(Dispatchers.Default) {
        val file = fileStorage.info(StorageDirectory.SETLISTS, fileName)
        if (file == null) {
            _newerFileNames.update { it - fileName }
            return@withContext null
        }
        if (file.size > ImportLimits.MAX_TEXT_FILE_SIZE) throw LibraryStorageException("\"$fileName\" is too large to be a setlist.")
        val document = try {
            fileStorage.readText(StorageDirectory.SETLISTS, fileName)?.let(SetlistDocumentFormat::decode)
        } catch (exception: NewerSetlistException) {
            _newerFileNames.update { it + fileName }
            throw exception
        }
        _newerFileNames.update { it - fileName }
        document?.toDatedModel(file.name, size = file.size)
    }

    /**
     * Every setlist has a day, so a file that names none - written before there were dates, by hand, or by an older
     * version on another device - is given the day it is first read on and saved with it at once, rather than being
     * read as today again tomorrow. Only [loadSetlist] does this, since its callers hold the repository's locks: the
     * bulk read would write back the text it read a moment ago over whatever replaced it since. The write announces no
     * library change and starts no sync run of its own; the next run carries it. A write that fails leaves the setlist
     * dated in memory only, to be tried again by the next read.
     */
    private suspend fun SetlistDocument.toDatedModel(fileName: String, size: Long): Setlist {
        val setlist = toListedModel(fileName, size = size)
        if (isDated) return setlist
        return try {
            saveSetlist(setlist)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not write the day into the setlist \"$fileName\": ${exception.message}")
            setlist
        }
    }

    override suspend fun createSetlist(title: String, description: String, date: LocalDate, isCountdownShown: Boolean, entries: List<Setlist.Entry>, closingBreaks: List<Setlist.Break>): Setlist {
        val fileName = fileStorage.uniqueName(StorageDirectory.SETLISTS, setlistFileName(title))
        val setlist = Setlist(
            fileName = fileName,
            title = title,
            description = description,
            date = date,
            isCountdownShown = isCountdownShown,
            isArchived = false,
            entries = entries,
            closingBreaks = closingBreaks,
            size = 0,
        )
        return saveSetlist(setlist)
    }

    /**
     * Returns [setlist] as the file now holds it: carrying the size of what was written, and naming each song once.
     * A model built in memory can name one twice - a song renamed onto the name of an entry whose file this device
     * does not have, see `RenameSongFileUseCaseImpl` - while the document never can (`toDocument`), and the caller
     * caches what comes back from here. The first mention wins, its transposition with it, which is the rule a file
     * edited by hand is read by (`toModel`).
     */
    override suspend fun saveSetlist(setlist: Setlist): Setlist {
        val deduplicated = setlist.respelled(fileStorage::listedNameOf)
        val text = SetlistDocumentFormat.encode(deduplicated.toDocument())
        fileStorage.writeText(directory = StorageDirectory.SETLISTS, name = deduplicated.fileName, text = text)
        // Every platform writes the text as UTF-8 with nothing before it, so this is the file's size without asking
        // the storage for it again.
        return deduplicated.copy(size = text.encodeToByteArray().size.toLong())
    }

    override suspend fun renameSetlist(setlist: Setlist, title: String, onBeforeDeletion: suspend (newFileName: String) -> Unit): Setlist {
        val renamed = setlist.copy(title = title)
        val desired = setlistFileName(title)
        // A title that normalizes to the name the file already has (a change of capitals, or of the punctuation the
        // name never carried) moves nothing: the file is where it belongs, and the copy would only be its own. Nor does
        // a title whose name is the one the stored title gives: a save of the edit dialog that only changed the
        // description, or nothing, is no reason to move a file named by hand or by an older rule, and a move reaches
        // every synced device as a deletion and a new file.
        if (setlist.fileName.isNamed(desired) || setlistFileName(setlist.title) == desired) {
            return saveSetlist(renamed)
        }
        val fileName = fileStorage.uniqueName(StorageDirectory.SETLISTS, desired, currentName = setlist.fileName)
        var moved = renamed
        fileStorage.moveFile(StorageDirectory.SETLISTS, currentName = setlist.fileName, newName = fileName) { name ->
            moved = saveSetlist(renamed.copy(fileName = name))
            onBeforeDeletion(fileName)
        }
        return moved.copy(fileName = fileName)
    }

    /** The file name is derived from the title rather than kept, so that an exported setlist keeps its identity. */
    override suspend fun parseSetlist(document: String): ParsedSetlist? = try {
        SetlistDocumentFormat.decode(document)
            .takeIf { it.title.isNotBlank() }
            ?.let { ParsedSetlist(setlist = it.toListedModel(setlistFileName(it.title), size = 0), isDated = it.isDated) }
    } catch (exception: NewerSetlistException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("Could not parse an imported setlist: ${exception.message}")
        null
    }

    override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist = setlist
        .copy(
            fileName = if (shouldReplace) {
                setlist.fileName
            } else {
                fileStorage.uniqueName(StorageDirectory.SETLISTS, setlist.fileName)
            },
        )
        .let { saveSetlist(it) }

    override suspend fun loadSetlistFileSizes() = fileStorage.list(StorageDirectory.SETLISTS)
        .filter { LibraryFiles.isSetlistFileName(it.name) }
        .associate { it.name to it.size }

    override suspend fun loadSetlistDocument(fileName: String) = fileStorage.readText(StorageDirectory.SETLISTS, fileName)

    override suspend fun noteCreated(fileName: String) = fileStorage.noteCreated(StorageDirectory.SETLISTS, listOf(fileName))

    override suspend fun deleteSetlist(fileName: String) {
        fileStorage.delete(StorageDirectory.SETLISTS, fileName)
        _newerFileNames.update { it - fileName }
    }

    /** The one place a setlist's document becomes the setlist everything above holds, its songs named as they are listed. */
    private fun SetlistDocument.toListedModel(fileName: String, size: Long) = toModel(fileName, size = size, undatedDay = today())
        .respelled(fileStorage::listedNameOf)

    private fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault())
}
