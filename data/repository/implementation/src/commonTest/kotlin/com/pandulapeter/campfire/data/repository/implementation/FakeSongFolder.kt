/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFile
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource

/** The library's folders for a test asking only whether the songs' one is there. */
internal class FakeSongFolder(
    private val isMissing: () -> Boolean,
) : LibraryFileLocalSource {

    override suspend fun isFolderMissing(kind: SyncCollection) = kind == LibraryCollections.SONGS && isMissing()

    override suspend fun loadLibraryFiles(): List<LibraryFile> = throw UnsupportedOperationException()

    override suspend fun readLibraryFile(kind: SyncCollection, name: String): ByteArray? = throw UnsupportedOperationException()

    override suspend fun libraryFileSize(kind: SyncCollection, name: String): Long? = throw UnsupportedOperationException()

    override suspend fun existingSpellingOf(kind: SyncCollection, name: String): String? = throw UnsupportedOperationException()

    override suspend fun writeLibraryFile(kind: SyncCollection, name: String, bytes: ByteArray): Unit = throw UnsupportedOperationException()

    override suspend fun writeLibraryFileToFreeName(
        kind: SyncCollection,
        desiredName: String,
        bytes: ByteArray,
        isTaken: (name: String) -> Boolean,
    ): String = throw UnsupportedOperationException()

    override suspend fun numberedVariantHolding(kind: SyncCollection, name: String, bytes: ByteArray): String? =
        throw UnsupportedOperationException()

    override suspend fun deleteLibraryFile(kind: SyncCollection, name: String): Unit = throw UnsupportedOperationException()

    override fun canHoldFileName(kind: SyncCollection, name: String): Boolean = throw UnsupportedOperationException()
}
