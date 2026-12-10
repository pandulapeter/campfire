/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.SyncKey

/**
 * Which documents of [target] a document of the referencing collection names (Campfire: a setlist, its songs), read only
 * to keep a planted document a document of the user's own names ([withUntouchedPlantedFilesLeftBehind]). Unlike
 * [SyncReferences], these keep nothing from deletion anywhere else: a document's fate is otherwise its own.
 */
internal class DocumentReferences(val target: SyncCollection, val namedBy: (ByteArray) -> Set<String>)

/**
 * The keys of [planted] that a local document of a referencing collection, not itself planted, names; null when one such
 * document could not be read (unreadable or too large in [localListing], or a read that failed). What cannot be read is
 * never read as naming nothing: the deletion's re-check under the lock compares only the planted document's own bytes,
 * so it would not save one an unread document names, and an upload too many is the safe side.
 */
internal suspend fun Map<SyncCollection, DocumentReferences>.namedByUnplanted(
    planted: Set<SyncKey>,
    localListing: LocalListing,
    libraryFileLocalSource: LibraryFileLocalSource,
    logger: Logger,
): Set<SyncKey>? {
    val targets = values.mapTo(mutableSetOf()) { it.target }
    val plantedTargets = planted.filter { it.kind in targets }
    if (plantedTargets.isEmpty()) return emptySet()
    if ((localListing.unreadable + localListing.tooLarge).any { it.kind in keys }) return null
    val named = mutableSetOf<SyncKey>()
    localListing.states.map { it.key }.filter { it.kind in keys && it !in planted }.forEach { document ->
        val references = getValue(document.kind)
        val names = logger.recovering(
            describe = { "Could not read \"${document.path}\": ${it.message}" },
            fallback = { null },
        ) { libraryFileLocalSource.readLibraryFile(document.kind, document.name)?.let(references.namedBy) } ?: return null
        plantedTargets.filterTo(named) { key -> key.kind == references.target && names.any { LibraryFiles.isSameLibraryName(it, key.name) } }
    }
    return named
}
