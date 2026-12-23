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

import com.pandulapeter.campfire.data.formats.zip.ZipException
import com.pandulapeter.campfire.data.formats.zip.ZipReader
import com.pandulapeter.campfire.data.formats.zip.EntryPolicy
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.source.local.api.FollowedCopyEnd
import com.pandulapeter.campfire.data.source.local.api.FollowedLocalSource
import com.pandulapeter.campfire.data.source.local.api.FollowedTake
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.NewerSetlistException
import com.pandulapeter.campfire.data.source.local.implementation.staging.ImportStaging
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.holdsSameBytesAs
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.use
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.time.Clock

/**
 * One zip a link in [StorageDirectory.FOLLOWED], `<key>.zip`, and the one waiting beside it, `<key>.next.zip`. Everything
 * runs under one lock: a file open for reading must not be replaced, which Windows would refuse and the others mix up.
 */
@Single
internal class FollowedLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val importStaging: ImportStaging,
    private val logger: Logger,
) : FollowedLocalSource {

    private val files = Mutex()

    override suspend fun load(key: String): FollowedBundle? = locked {
        val name = nameOf(key)
        val modifiedAt = fileStorage.info(DIRECTORY, name)?.lastModified ?: return@locked null
        logger.recovering(describe = { "Could not read a followed link: ${it.message}" }, fallback = { null }) {
            open(name)?.use { FollowedCopyReader.read(it, key = key, modifiedAt = modifiedAt, readsEverything = false) }
        }
    }

    override suspend fun readSong(name: FollowedName): String? = readText(name, LibraryFiles::isSongFileName)

    override suspend fun readSetlistDocument(name: FollowedName): String? = readText(name, LibraryFiles::isSetlistFileName)

    private suspend fun readText(name: FollowedName, isWanted: (fileName: String) -> Boolean): String? = locked {
        if (!isWanted(name.fileName)) return@locked null
        readEntry(name.key, entryName = name.fileName, maxSize = ImportLimits.MAX_TEXT_FILE_SIZE)?.decodeLibraryText()
    }

    override suspend fun readLibraryFile(key: String, fileName: String): ByteArray? = locked {
        if (!LibraryFiles.isLibraryFileName(fileName)) return@locked null
        // The name says what the file holds, and the library's pictures are looked up by it: one that holds anything else
        // would stand in for a picture of the user's own.
        readEntry(key, entryName = LibraryFiles.ARCHIVE_FILES_FOLDER + fileName, maxSize = ImportLimits.MAX_ATTACHMENT_FILE_SIZE)
            ?.takeIf { LibraryFiles.isLibraryFileNamedFor(fileName, Sha256.hashToHexYielding(it)) }
    }

    override suspend fun take(key: String, kind: SharedLinkKind, file: StagedFile, isWaiting: Boolean): FollowedTake = locked {
        val bundle = importStaging.openSource(file)?.use { staged ->
            val isSame = open(newestNameOf(key))?.use { it.holdsSameBytesAs(staged) } == true
            if (isSame) return@locked FollowedTake.Same
            try {
                FollowedCopyReader.read(staged, key = key, modifiedAt = Clock.System.now().toEpochMilliseconds(), readsEverything = true)
            } catch (_: NewerSetlistException) {
                return@locked FollowedTake.FromNewerVersion
            } catch (exception: ZipException) {
                logger.log("A followed link's new version is damaged: ${exception.message}")
                null
            } catch (exception: IllegalArgumentException) {
                logger.log("A followed link's new version cannot be read: ${exception.message}")
                null
            }
        }
        if (bundle == null || (if (kind == SharedLinkKind.SETLIST) bundle.setlist == null else bundle.songs.isEmpty())) return@locked FollowedTake.Unreadable
        val location = importStaging.locate(file) ?: throw LibraryStorageException("The staged file \"${file.name}\" is gone.")
        // A copy, since the import the link was followed from still reads its own.
        fileStorage.copyInto(from = location.directory, fromName = location.name, to = DIRECTORY, toName = if (isWaiting) waitingNameOf(key) else nameOf(key))
        if (!isWaiting) fileStorage.delete(DIRECTORY, waitingNameOf(key))
        FollowedTake.Taken(bundle)
    }

    override suspend fun promote(key: String): Boolean = locked {
        if (!fileStorage.exists(DIRECTORY, waitingNameOf(key))) return@locked false
        fileStorage.moveInto(from = DIRECTORY, fromName = waitingNameOf(key), to = DIRECTORY, toName = nameOf(key))
        true
    }

    override suspend fun endOf(key: String): FollowedCopyEnd? = locked {
        open(newestNameOf(key))?.use { source ->
            val zip = FileZipSource(source)
            val size = (ZipReader.open(zip).centralDirectorySize + END_RECORD_SIZE).coerceAtMost(minOf(source.size, MAX_END_SIZE)).toInt()
            val end = ByteArray(size).also { zip.read(position = source.size - size, buffer = it, offset = 0, length = size) }
            FollowedCopyEnd(size = size, version = SharedCopyCheck.versionOf(size = source.size, end = end))
        }
    }

    override suspend fun stage(key: String): StagedFile? = locked {
        open(nameOf(key))?.use { source ->
            val request = importStaging.newRequest()
            try {
                val sink = importStaging.openArchive(request, announcedSize = source.size)
                try {
                    source.copyWhole(sink::write)
                    sink.finish()
                } catch (throwable: Throwable) {
                    withContext(NonCancellable) { sink.abandon() }
                    throw throwable
                }
            } catch (throwable: Throwable) {
                importStaging.deleteRequest(request)
                throw throwable
            }
        }
    }

    override suspend fun write(key: String, sink: ExportSink): Boolean = locked {
        open(nameOf(key))?.use { source -> source.copyWhole(sink::write) } != null
    }

    override suspend fun delete(key: String) = locked {
        fileStorage.delete(DIRECTORY, waitingNameOf(key))
        fileStorage.delete(DIRECTORY, nameOf(key))
    }

    override suspend fun deleteAllBut(keys: Set<String>) = locked {
        val kept = keys.flatMapTo(mutableSetOf()) { listOf(nameOf(it), waitingNameOf(it)) }
        fileStorage.listNames(DIRECTORY).filterNot { it in kept }.forEach { fileStorage.delete(DIRECTORY, it) }
    }

    private suspend fun FileSource.copyWhole(write: suspend (bytes: ByteArray, offset: Int, length: Int) -> Unit) {
        val buffer = ByteArray(COPY_CHUNK_SIZE)
        var position = 0L
        while (position < size) {
            val read = read(position, buffer, 0, buffer.size)
            if (read <= 0) throw LibraryStorageException("A followed link's file ended before the size it was opened with.")
            write(buffer, 0, read)
            position += read
        }
    }

    private suspend fun readEntry(key: String, entryName: String, maxSize: Long): ByteArray? = open(nameOf(key))?.use { source ->
        ZipReader.read(
            source = FileZipSource(source),
            maxTotalSize = maxSize,
            limitOf = { name, _ -> if (name == entryName) EntryPolicy.Read(maxSize) else EntryPolicy.Skip },
        ).entries.firstOrNull()?.bytes
    }

    private suspend fun newestNameOf(key: String) = waitingNameOf(key).takeIf { fileStorage.exists(DIRECTORY, it) } ?: nameOf(key)

    private suspend fun open(name: String): FileSource? = fileStorage.openSource(DIRECTORY, name)

    private suspend fun <T> locked(block: suspend () -> T): T = files.withLock { withContext(Dispatchers.Default) { block() } }

    private fun nameOf(key: String) = "$key.zip"

    private fun waitingNameOf(key: String) = "$key.next.zip"

    private companion object {
        val DIRECTORY = StorageDirectory.FOLLOWED

        /** The record a zip ends in after its directory, which the copies carry no comment in. */
        const val END_RECORD_SIZE = 22L

        /** More than the directory of any copy an app packs; what bounds the request made for as much. */
        const val MAX_END_SIZE = 1024 * 1024L
        const val COPY_CHUNK_SIZE = 64 * 1024
    }
}
