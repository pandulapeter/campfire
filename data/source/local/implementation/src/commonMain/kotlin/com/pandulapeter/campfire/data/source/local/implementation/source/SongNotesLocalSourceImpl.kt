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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.SongNotesLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.model.SongNotesDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.BatchRead
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/** Documents are decoded and encoded on [Dispatchers.Default], as setlists are decoded there. */
@Single
internal class SongNotesLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : SongNotesLocalSource {

    override suspend fun loadAll() = withContext(Dispatchers.Default) {
        val unreadable = mutableSetOf<String>()
        fun leave(fileName: String, reason: String?) = null.also {
            unreadable += fileName
            logger.log("Left the notes \"$fileName\" alone: $reason")
        }
        val (files, oversized) = fileStorage.list(StorageDirectory.NOTES)
            .filter { LibraryFiles.isNotesFileName(it.name) }
            .partition { it.size <= ImportLimits.MAX_TEXT_FILE_SIZE }
        oversized.forEach { leave(it.name, "${it.size} bytes is more than notes can hold.") }
        val names = files.map { it.name }
        val readable = names.zip(fileStorage.readTexts(StorageDirectory.NOTES, names)).mapNotNull { (name, answer) ->
            when (answer) {
                is BatchRead.Text -> try {
                    SongNotesDocumentFormat.decode(name, answer.text)
                } catch (exception: IllegalArgumentException) {
                    leave(name, exception.message?.lineSequence()?.first())
                }
                BatchRead.Missing -> null
                is BatchRead.Failed -> leave(name, answer.cause.message)
            }
        }
        SongNotesLocalSource.LoadedNotes(readable = readable, unreadable = unreadable)
    }

    override suspend fun load(fileName: String) = withContext(Dispatchers.Default) {
        val size = fileStorage.info(StorageDirectory.NOTES, fileName)?.size ?: 0
        if (size > ImportLimits.MAX_TEXT_FILE_SIZE) throw LibraryStorageException("\"$fileName\" is too large to be notes.")
        // Asked whatever the line above found: only a read tells a file that is not there from one that cannot be looked at.
        fileStorage.readText(StorageDirectory.NOTES, fileName)?.let { SongNotesDocumentFormat.decode(fileName, it) }
    }

    override suspend fun save(notes: SongNotes) = withContext(Dispatchers.Default) {
        require(LibraryFiles.isNotesFileName(notes.fileName)) { "Not the name of notes: \"${notes.fileName}\"." }
        val text = SongNotesDocumentFormat.encode(notes)
        if (text.encodeToByteArray().size > ImportLimits.MAX_TEXT_FILE_SIZE || !SongNotesDocumentFormat.isWithinBounds(text)) {
            throw LibraryStorageException("The notes \"${notes.fileName}\" are more than one song's can hold.")
        }
        fileStorage.writeText(directory = StorageDirectory.NOTES, name = notes.fileName, text = text)
    }
}
