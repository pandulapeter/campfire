/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.storage.file

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.CreatedLibraryFiles
import com.pandulapeter.campfire.data.source.local.implementation.source.CreatedLibraryFilesImpl

/**
 * The [FileStorage] the app writes the user's files through: a song, setlist, or style written where there is none is
 * marked in [createdLibraryFiles] first. Here rather than in the sources, so that no way to create one, a later one
 * included, can leave the mark out.
 */
internal class MarkingFileStorage(
    private val delegate: FileStorage,
    private val createdLibraryFiles: CreatedLibraryFilesImpl,
) : FileStorage by delegate {

    override suspend fun writeText(directory: StorageDirectory, name: String, text: String) {
        markIfNew(directory, name)
        delegate.writeText(directory, name, text)
    }

    override suspend fun writeBytes(directory: StorageDirectory, name: String, bytes: ByteArray) {
        markIfNew(directory, name)
        delegate.writeBytes(directory, name, bytes)
    }

    override suspend fun moveInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) {
        markIfNew(to, toName)
        delegate.moveInto(from, fromName, to, toName)
    }

    override suspend fun copyInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) {
        markIfNew(to, toName)
        delegate.copyInto(from, fromName, to, toName)
    }

    override suspend fun noteCreated(directory: StorageDirectory, names: Collection<String>) {
        val kind = directory.markedCollection ?: return
        createdLibraryFiles.mark(names.map { CreatedLibraryFiles.pathOf(kind, it) })
    }

    private suspend fun markIfNew(directory: StorageDirectory, name: String) {
        val kind = directory.markedCollection ?: return
        if (!delegate.exists(directory, name)) createdLibraryFiles.mark(listOf(CreatedLibraryFiles.pathOf(kind, name)))
    }

    private val StorageDirectory.markedCollection
        get() = when (this) {
            StorageDirectory.SONGS -> LibraryCollections.SONGS
            StorageDirectory.SETLISTS -> LibraryCollections.SETLISTS
            StorageDirectory.STYLES -> LibraryCollections.STYLES
            else -> null
        }
}
