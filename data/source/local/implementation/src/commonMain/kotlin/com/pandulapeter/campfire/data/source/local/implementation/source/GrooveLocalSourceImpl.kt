/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.source.local.api.GrooveLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.grooveFileName
import com.pandulapeter.campfire.data.source.local.implementation.isNamed
import com.pandulapeter.campfire.data.source.local.implementation.moveFile
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.BatchRead
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.uniqueName
import com.pandulapeter.campfire.data.source.local.implementation.withoutExtension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/** Grooves are read on [Dispatchers.Default], each text parsed for its style's name, as setlists are decoded there. */
@Single
internal class GrooveLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : GrooveLocalSource {

    override suspend fun loadGrooves(): List<Groove> = withContext(Dispatchers.Default) {
        val files = fileStorage.list(StorageDirectory.GROOVES)
            .filter { LibraryFiles.isGrooveFileName(it.name) }
            .filter { file ->
                (file.size <= ImportLimits.MAX_TEXT_FILE_SIZE).also { isReadable ->
                    if (!isReadable) logger.log("Skipped the groove \"${file.name}\": ${file.size} bytes is more than a groove can hold.")
                }
            }
        files.zip(fileStorage.readTexts(StorageDirectory.GROOVES, files.map { it.name })).mapNotNull { (file, answer) ->
            when (answer) {
                is BatchRead.Text -> grooveOf(file.name, answer.text, size = file.size)
                BatchRead.Missing -> null
                // Skipped rather than thrown, as a setlist is: one unreadable groove would otherwise empty the list and
                // stop a library backup, which needs every groove read.
                is BatchRead.Failed -> null.also { logger.log("Could not read the groove \"${file.name}\": ${answer.cause.message}") }
            }
        }
    }

    override suspend fun loadGroove(fileName: String): Groove? = withContext(Dispatchers.Default) {
        val size = fileStorage.info(StorageDirectory.GROOVES, fileName)?.size ?: return@withContext null
        if (size > ImportLimits.MAX_TEXT_FILE_SIZE) throw LibraryStorageException("\"$fileName\" is too large to be a groove.")
        fileStorage.readText(StorageDirectory.GROOVES, fileName)?.let { grooveOf(fileName, it, size = size) }
    }

    override suspend fun createGroove(text: String): Groove =
        saveGroove(fileStorage.uniqueName(StorageDirectory.GROOVES, grooveFileName(styleNameIn(text).orEmpty())), text)

    override suspend fun saveGroove(fileName: String, text: String): Groove {
        fileStorage.writeText(directory = StorageDirectory.GROOVES, name = fileName, text = text)
        // Every platform writes the text as UTF-8 with nothing before it, so this is the file's size without asking the
        // storage for it again.
        return grooveOf(fileName, text, size = text.encodeToByteArray().size.toLong())
    }

    override suspend fun renameGroove(fileName: String, text: String): Groove {
        val desired = grooveFileName(styleNameIn(text).orEmpty())
        // As a setlist's title does: a name that normalizes to the file's own, or to the one the stored style's name gave,
        // moves nothing, since a move reaches every synced device as a deletion and a new file.
        val storedName = fileStorage.readText(StorageDirectory.GROOVES, fileName)?.let(::styleNameIn)
        if (fileName.isNamed(desired) || (storedName != null && grooveFileName(storedName) == desired)) {
            return saveGroove(fileName, text)
        }
        val newName = fileStorage.uniqueName(StorageDirectory.GROOVES, desired, currentName = fileName)
        var moved: Groove? = null
        fileStorage.moveFile(StorageDirectory.GROOVES, currentName = fileName, newName = newName) { name ->
            moved = saveGroove(name, text)
        }
        return checkNotNull(moved).copy(fileName = newName)
    }

    override suspend fun parseGroove(fileName: String, text: String): Groove = withContext(Dispatchers.Default) {
        val name = styleNameIn(text) ?: fileName.withoutExtension()
        Groove(fileName = grooveFileName(name), name = name, text = text, size = 0)
    }

    override suspend fun importGroove(groove: Groove, shouldReplace: Boolean): Groove {
        val fileName = if (shouldReplace) groove.fileName else fileStorage.uniqueName(StorageDirectory.GROOVES, groove.fileName)
        return saveGroove(fileName, groove.text)
    }

    override suspend fun loadGrooveFileSizes() = fileStorage.list(StorageDirectory.GROOVES)
        .filter { LibraryFiles.isGrooveFileName(it.name) }
        .associate { it.name to it.size }

    override suspend fun deleteGroove(fileName: String) = fileStorage.delete(StorageDirectory.GROOVES, fileName)

    /** A file holding no style (written by hand, or by a later version) is still listed, by its file's base name. */
    private fun grooveOf(fileName: String, text: String, size: Long) = Groove(
        fileName = fileName,
        name = styleNameIn(text) ?: fileName.withoutExtension(),
        text = text,
        size = size,
    )

    /** The name of the first style [text] holds, or null where it holds none or one without a name. */
    private fun styleNameIn(text: String) = ChordProBacking.stylesIn(text).firstOrNull()?.name?.takeIf { it.isNotBlank() }
}
