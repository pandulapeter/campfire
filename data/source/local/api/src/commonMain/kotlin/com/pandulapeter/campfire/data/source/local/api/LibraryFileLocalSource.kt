/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.library.LibraryFile
import com.pandulapeter.campfire.data.model.library.SyncCollection

/**
 * The library as bytes, which is what sync moves around. The other local sources hand out parsed models; this one
 * deliberately does not look inside the files at all, so that a song Campfire cannot parse still travels between
 * devices unchanged.
 *
 * Everything a caller can name is a (collection, file name) pair, the same flat shape as `FileStorage`.
 */
interface LibraryFileLocalSource {

    /**
     * Every file of every collection of the library, by the collection's own rule (`SyncCollection.matches`).
     * Whatever else the user keeps in the folder - files with another extension, the hidden ones a file manager
     * writes for itself - is left where it is rather than uploaded to their cloud storage.
     */
    suspend fun loadLibraryFiles(): List<LibraryFile>

    /**
     * Whether the folder of [kind] is not there at all: never written to on this device, or moved or deleted from outside
     * the app, which deletes files and never the folder. [loadLibraryFiles] lists such a folder as an empty one.
     */
    suspend fun isFolderMissing(kind: SyncCollection): Boolean

    /**
     * Null if the file does not exist, and only then: a file that is there but cannot be read throws
     * [LibraryStorageException]. Sync is why the two must never be confused - a file reported as missing is planned
     * as a deletion, and that deletion reaches every other device.
     */
    suspend fun readLibraryFile(kind: SyncCollection, name: String): ByteArray?

    /** The file's size without reading it, null where it is not there. */
    suspend fun libraryFileSize(kind: SyncCollection, name: String): Long?

    /**
     * The name a file here has that is [name] under any case or Unicode form (`LibraryFiles.isSameLibraryName`):
     * [name] itself where the file system finds it, else the first listed spelling of it, or null where there is none.
     * Sync asks it just before writing over a name, since a file made under another spelling meanwhile is the same file
     * to the cloud folder and every other device, but a second one to a file system that tells spellings apart
     * (Android, Linux, the web). Costs one listing where [name] itself is missing.
     */
    suspend fun existingSpellingOf(kind: SyncCollection, name: String): String?

    /** Creates the file or overwrites it. */
    suspend fun writeLibraryFile(kind: SyncCollection, name: String, bytes: ByteArray)

    /**
     * Writes [bytes] under the first free variant of [desiredName] (" (2)", " (3)"…) and returns the name it got.
     * This is what an incoming copy of a file that changed on both sides lands under: nothing is ever overwritten
     * implicitly, here as everywhere else in the library. A name [isTaken] answers yes to is not free either, which is
     * how sync keeps the copy off a name the cloud folder already holds for a file that has not come down yet.
     */
    suspend fun writeLibraryFileToFreeName(
        kind: SyncCollection,
        desiredName: String,
        bytes: ByteArray,
        isTaken: (name: String) -> Boolean = { false },
    ): String

    /**
     * The first existing numbered variant of [name] - a name [writeLibraryFileToFreeName] could have given a copy of it,
     * under any case or Unicode form - whose bytes are exactly [bytes], or null. Sync asks before writing a conflict
     * copy, so that one incoming version gets one copy however many attempts it takes to settle the file.
     */
    suspend fun numberedVariantHolding(kind: SyncCollection, name: String, bytes: ByteArray): String?

    suspend fun deleteLibraryFile(kind: SyncCollection, name: String)

    /**
     * Whether this device's file system can hold a library file called [name] at all. Every platform answers no for a
     * name that is a path or nothing (a `/` or `\` in it, `.`, `..`), and Windows also for a name another platform
     * allows (`? : * " < > |` among others); sync leaves such a file where it is rather than failing on it every run.
     */
    fun canHoldFileName(kind: SyncCollection, name: String): Boolean
}

/**
 * A library file that is there but could not be read or written: data protection before the first unlock, a file
 * being replaced by another app in the middle of a read, a permission that was taken away. Thrown instead of being
 * passed off as a missing file, which a caller would act on - see [LibraryFileLocalSource.readLibraryFile].
 */
class LibraryStorageException(message: String, cause: Throwable? = null) : Exception(message, cause)
