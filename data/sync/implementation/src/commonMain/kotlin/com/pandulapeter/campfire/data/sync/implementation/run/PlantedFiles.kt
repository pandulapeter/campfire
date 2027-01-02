/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.sync.implementation.LocalFileState
import com.pandulapeter.campfire.data.sync.implementation.RemoteFileState
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation

/**
 * What [withUntouchedPlantedFilesLeftBehind] made of a plan: its [operations], and whether the planted files are decided
 * to go up ([goUp]), which the index keeps until a run completes (`SyncIndexDocument.plantedFilesGoUp`).
 */
internal data class PlantedFilesPlan(val operations: List<SyncOperation>, val goUp: Boolean)

/**
 * This plan with the upload of every document the app planted and nobody has touched since turned into its deletion
 * here, on a device joining a folder that already holds a library ([SyncCollection.countsAsLibrary]): one in use has
 * its own say about the demo (its owner may have deleted it long ago), and uploading it would undo that on every device. A device joining is one
 * no run of which has got to its end with this account's folder ([hasSynced]), so a first run cut short, stopped by a
 * question, or failed is still joining when it is taken up again; on one that has synced with the folder, a demo file
 * the index does not know is one the user asked back after deleting it, and goes up like any file they add. Into an
 * empty folder it goes up like any other file, and one edited here is the user's and goes up anywhere, taking the
 * untouched ones with it. One a document of the user's own here names ([namedByUnplanted]: Campfire's setlist naming a
 * demo song) goes up as well, or that document would name a file that exists nowhere; null from it, a document it could
 * not read, keeps them all. The deletion is decided again under the lock against the planted bytes
 * ([SyncOperation.DeleteLocal.plantedHash]), so an edit made meanwhile goes up instead, and the deletion guard does not
 * count it, since nothing anybody wrote goes with it.
 *
 * The decision that they go up, for an empty folder or for one edited here, is taken once and kept until a run completes
 * ([plantedFilesGoUp]): the first uploads make the folder one in use and the edited file one in step, so a later pass, or
 * the run taking up one cut short, would otherwise delete the rest here. The decision to leave them behind is taken again
 * on each pass, which finds the same folder in use.
 */
internal suspend fun List<SyncOperation>.withUntouchedPlantedFilesLeftBehind(
    local: List<LocalFileState>,
    remote: List<RemoteFileState>,
    hasSynced: Boolean,
    plantedFilesGoUp: Boolean,
    plantedContentHash: suspend (SyncKey) -> String?,
    namedByUnplanted: suspend (planted: Set<SyncKey>) -> Set<SyncKey>?,
): PlantedFilesPlan {
    if (hasSynced || plantedFilesGoUp) return PlantedFilesPlan(operations = this, goUp = plantedFilesGoUp)
    val localHashes = local.associate { it.key to it.hash }
    val planted = filter { operation ->
        operation is SyncOperation.Upload && operation.expectedRevision == null && operation.key.kind.isDocument
    }.mapNotNull { operation -> plantedContentHash(operation.key)?.let { operation.key to it } }.toMap()
    // The planted documents name each other (Campfire's demo setlist its songs): one edited here goes up, so they all do,
    // or it would name documents that exist nowhere.
    val goUp = planted.isNotEmpty() && (remote.none { it.key.kind.countsAsLibrary } || planted.any { (key, hash) -> hash != localHashes[key] })
    if (planted.isEmpty() || goUp) return PlantedFilesPlan(operations = this, goUp = goUp)
    val named = namedByUnplanted(planted.keys) ?: return PlantedFilesPlan(operations = this, goUp = false)
    val operations = map { operation ->
        planted[operation.key]?.takeIf { operation.key !in named }?.let { SyncOperation.DeleteLocal(operation.key, plantedHash = it) } ?: operation
    }
    return PlantedFilesPlan(operations = operations, goUp = false)
}
