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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.source.local.api.StyleLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.styleFileName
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

/** Styles are read on [Dispatchers.Default], each text parsed for its style's name, as setlists are decoded there. */
@Single
internal class StyleLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : StyleLocalSource {

    override suspend fun loadStyles(): List<LibraryStyle> = withContext(Dispatchers.Default) {
        val files = fileStorage.list(StorageDirectory.STYLES)
            .filter { LibraryFiles.isStyleFileName(it.name) }
            .filter { file ->
                (file.size <= ImportLimits.MAX_TEXT_FILE_SIZE).also { isReadable ->
                    if (!isReadable) logger.log("Skipped the style \"${file.name}\": ${file.size} bytes is more than a style can hold.")
                }
            }
        files.zip(fileStorage.readTexts(StorageDirectory.STYLES, files.map { it.name })).mapNotNull { (file, answer) ->
            when (answer) {
                is BatchRead.Text -> styleOf(file.name, answer.text, size = file.size)
                BatchRead.Missing -> null
                // Skipped rather than thrown, as a setlist is: one unreadable style would otherwise empty the list and
                // stop a library backup, which needs every style read.
                is BatchRead.Failed -> null.also { logger.log("Could not read the style \"${file.name}\": ${answer.cause.message}") }
            }
        }
    }

    override suspend fun loadStyle(fileName: String): LibraryStyle? = withContext(Dispatchers.Default) {
        val file = fileStorage.info(StorageDirectory.STYLES, fileName) ?: return@withContext null
        if (file.size > ImportLimits.MAX_TEXT_FILE_SIZE) throw LibraryStorageException("\"$fileName\" is too large to be a style.")
        fileStorage.readText(StorageDirectory.STYLES, fileName)?.let { styleOf(file.name, it, size = file.size) }
    }

    override suspend fun createStyle(text: String): LibraryStyle =
        saveStyle(fileStorage.uniqueName(StorageDirectory.STYLES, styleFileName(styleNameIn(text).orEmpty())), text)

    override suspend fun saveStyle(fileName: String, text: String): LibraryStyle {
        fileStorage.writeText(directory = StorageDirectory.STYLES, name = fileName, text = text)
        // Every platform writes the text as UTF-8 with nothing before it, so this is the file's size without asking the
        // storage for it again.
        return styleOf(fileName, text, size = text.encodeToByteArray().size.toLong())
    }

    override suspend fun renameStyle(fileName: String, text: String): LibraryStyle {
        val desired = styleFileName(styleNameIn(text).orEmpty())
        // As a setlist's title does: a name that normalizes to the file's own, or to the one the stored style's name gave,
        // moves nothing, since a move reaches every synced device as a deletion and a new file.
        val storedName = fileStorage.readText(StorageDirectory.STYLES, fileName)?.let(::styleNameIn)
        if (fileName.isNamed(desired) || (storedName != null && styleFileName(storedName) == desired)) {
            return saveStyle(fileName, text)
        }
        val newName = fileStorage.uniqueName(StorageDirectory.STYLES, desired, currentName = fileName)
        var moved: LibraryStyle? = null
        fileStorage.moveFile(StorageDirectory.STYLES, currentName = fileName, newName = newName) { name ->
            moved = saveStyle(name, text)
        }
        return checkNotNull(moved).copy(fileName = newName)
    }

    override suspend fun parseStyle(fileName: String, text: String): LibraryStyle = withContext(Dispatchers.Default) {
        val name = styleNameIn(text) ?: fileName.withoutExtension()
        LibraryStyle(fileName = styleFileName(name), name = name, text = text, size = 0)
    }

    override suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean): LibraryStyle {
        val fileName = if (shouldReplace) style.fileName else fileStorage.uniqueName(StorageDirectory.STYLES, style.fileName)
        return saveStyle(fileName, style.text)
    }

    override suspend fun loadStyleFileSizes() = fileStorage.list(StorageDirectory.STYLES)
        .filter { LibraryFiles.isStyleFileName(it.name) }
        .associate { it.name to it.size }

    override suspend fun deleteStyle(fileName: String) = fileStorage.delete(StorageDirectory.STYLES, fileName)

    /** A file holding no style (written by hand, or by a later version) is still listed, by its file's base name. */
    private fun styleOf(fileName: String, text: String, size: Long) = LibraryStyle(
        fileName = fileName,
        name = styleNameIn(text) ?: fileName.withoutExtension(),
        text = text,
        size = size,
    )

    /** The name of the first style [text] holds, or null where it holds none or one without a name. */
    private fun styleNameIn(text: String) = ChordProBacking.stylesIn(text).firstOrNull()?.name?.takeIf { it.isNotBlank() }
}
