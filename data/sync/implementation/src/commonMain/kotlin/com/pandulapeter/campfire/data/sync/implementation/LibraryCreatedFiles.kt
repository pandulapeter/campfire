/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.CreatedLibraryFiles
import com.pandulapeter.campfire.data.sync.implementation.run.CreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.run.folded
import org.koin.core.annotation.Single

/** Campfire's record of the files the user put into the library, as the engine asks for it. */
@Single
internal class LibraryCreatedFiles(
    private val createdLibraryFiles: CreatedLibraryFiles,
) : CreatedFiles {

    override suspend fun marks() = createdLibraryFiles.marks().mapNotNull { (path, generation) ->
        SyncKey.fromPath(path, LibraryCollections.all)?.let { it to generation }
    }.toMap()

    override suspend fun markOf(key: SyncKey) = createdLibraryFiles.markAt(key.folded().path)

    override suspend fun forget(marks: Map<SyncKey, Long>) = createdLibraryFiles.forget(marks.mapKeys { (key, _) -> key.path })

    override suspend fun clear() = createdLibraryFiles.clear()
}
