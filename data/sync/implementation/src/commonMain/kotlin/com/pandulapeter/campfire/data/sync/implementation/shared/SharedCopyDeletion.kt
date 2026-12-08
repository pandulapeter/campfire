/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import kotlinx.coroutines.CancellationException

/**
 * Deletes the shared copy [shareId], asked by its link's parts too ([linkParts], empty where no entry names the share),
 * an id that no copy can have counting as one already gone. The folder refuses such an id before any request
 * ([SyncFolder.uploadSharedFile]), and the account's list, which anyone can edit by hand, may hold one: thrown, it would
 * stop every later stop of the journal and every Stop sharing everything at the same entry.
 */
internal suspend fun SyncFolder.deleteSharedCopy(shareId: String, linkParts: List<String>) {
    try {
        deleteSharedFile(shareId, linkParts)
    } catch (_: IllegalArgumentException) {
        // No copy is named by it, so there is none to delete and nothing left that its link could serve.
    }
}

/**
 * Whether the shared copy of [entry] is in the folder, asked by its share id and its link's parts; a share id that no
 * copy can have counts as none, as in [deleteSharedCopy].
 */
internal suspend fun SyncFolder.holdsSharedCopy(entry: SharedLinksEntry) = try {
    hasSharedFile(entry.shareId, entry.linkParts)
} catch (_: IllegalArgumentException) {
    false
}

/**
 * Deletes the copies of [stopped] once more (share ids, each with the link parts its entry named before it went), shares
 * whose entries the list no longer names, best effort. A device whose
 * run read the list before a stop may upload a copy after the stop deleted it, against the revision it listed, and the
 * service may write such an upload as a new file rather than refusing it (measured on Dropbox). So a stop deletes its
 * copies again once their entries are gone, catching every upload made before that, and a run's step deletes a copy it
 * uploaded whose entry its edit finds gone, catching every upload made after: an entry once gone never comes back. On
 * Google Drive, whose copies are updated in place, that upload is a conflict and writes nothing, so the second
 * deletion finds nothing to delete, harmlessly.
 */
internal suspend fun SyncFolder.deleteStoppedCopies(stopped: Map<String, List<String>>, logger: Logger) = stopped.forEach { (shareId, linkParts) ->
    try {
        deleteSharedCopy(shareId, linkParts)
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("Could not delete the stopped shared copy $shareId again: ${exception::class.simpleName}")
    }
}

/** The link parts of the share [shareId] in this list, empty where it names none. */
internal fun SharedLinksDocument.linkPartsOf(shareId: String) = links.firstOrNull { it.shareId == shareId }?.linkParts.orEmpty()
