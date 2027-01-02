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

import com.pandulapeter.campfire.data.model.library.LibraryFile
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import com.pandulapeter.campfire.data.source.local.implementation.arrivingCollisionSuffix
import com.pandulapeter.campfire.data.source.local.implementation.arrivingVariantNumberOf
import com.pandulapeter.campfire.data.source.local.implementation.uniqueName
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Built in the module over the platform's own files (`PlatformStorage`), since sync's writes are not the user's. */
internal class LibraryFileLocalSourceImpl(
    private val fileStorage: FileStorage,
) : LibraryFileLocalSource {

    override suspend fun loadLibraryFiles(): List<LibraryFile> = coroutineScope {
        LibraryCollections.all
            .map { kind -> async { fileStorage.list(kind.directory).filter { kind.matches(it.name) }.map { it.toLibraryFile(kind) } } }
            .awaitAll()
            .flatten()
    }

    override suspend fun isFolderMissing(kind: SyncCollection) = !fileStorage.isDirectoryThere(kind.directory)

    override suspend fun readLibraryFile(kind: SyncCollection, name: String) = fileStorage.readBytes(kind.directory, name)

    override suspend fun libraryFileSize(kind: SyncCollection, name: String) = fileStorage.info(kind.directory, name)?.size

    override suspend fun existingSpellingOf(kind: SyncCollection, name: String) = if (fileStorage.exists(kind.directory, name)) {
        name
    } else {
        // Folded once rather than for every name listed: sync asks this of every file it brings down, so a first sync
        // lists the folder as many times as it has files.
        val folded = LibraryFiles.identityKey(name)
        fileStorage.listNames(kind.directory).firstOrNull { LibraryFiles.identityKey(it) == folded }
    }

    override suspend fun writeLibraryFile(kind: SyncCollection, name: String, bytes: ByteArray) = fileStorage.writeBytes(kind.directory, name, bytes)

    override suspend fun writeLibraryFileToFreeName(
        kind: SyncCollection,
        desiredName: String,
        bytes: ByteArray,
        isTaken: (name: String) -> Boolean,
    ): String {
        val name = fileStorage.uniqueName(kind.directory, desiredName, ::arrivingCollisionSuffix, isTaken = isTaken)
        fileStorage.writeBytes(kind.directory, name, bytes)
        return name
    }

    override suspend fun numberedVariantHolding(kind: SyncCollection, name: String, bytes: ByteArray): String? = fileStorage
        .listNames(kind.directory)
        .mapNotNull { candidate -> candidate.arrivingVariantNumberOf(name)?.let { number -> number to candidate } }
        .sortedBy { (number, _) -> number }
        // Bytes rather than a hash from the pass's listing: the file may have changed since, and this runs under the lock.
        .firstOrNull { (_, candidate) -> fileStorage.readBytes(kind.directory, candidate)?.contentEquals(bytes) == true }
        ?.second

    override suspend fun deleteLibraryFile(kind: SyncCollection, name: String) = fileStorage.delete(kind.directory, name)

    override fun canHoldFileName(kind: SyncCollection, name: String) = fileStorage.canHoldFileName(name)

    private fun StoredFileInfo.toLibraryFile(kind: SyncCollection) =
        LibraryFile(kind = kind, name = name, size = size, lastModified = lastModified)

    private val SyncCollection.directory
        get() = when (this) {
            LibraryCollections.SONGS -> StorageDirectory.SONGS
            LibraryCollections.SETLISTS -> StorageDirectory.SETLISTS
            LibraryCollections.STYLES -> StorageDirectory.STYLES
            LibraryCollections.FILES -> StorageDirectory.FILES
            LibraryCollections.NOTES -> StorageDirectory.NOTES
            LibraryCollections.NOTE_PICTURES -> StorageDirectory.NOTE_PICTURES
            else -> throw IllegalArgumentException("Not a collection of the library: $id")
        }
}
