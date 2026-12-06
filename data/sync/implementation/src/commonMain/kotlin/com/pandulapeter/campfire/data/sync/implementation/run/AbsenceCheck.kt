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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRunEndingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation
import kotlinx.coroutines.CancellationException

/**
 * The plan without the deletions here of files the folder still holds although the listing left them out
 * ([SyncFolder.stillHolds]), asked before the deletion guard counts: a listing that was wrong then raises no question
 * and deletes nothing, and the next run's listing settles those files. Their index entries stay as they are, so a run
 * killed afterwards reads nothing of them as this device's own deletion.
 *
 * A refusal to answer that does not end the run keeps every one of them: deleting on a guess is what this exists to stop.
 */
internal suspend fun List<SyncOperation>.withoutDeletionsTheFolderDenies(
    provider: SyncFolder,
    index: Map<SyncKey, SyncIndexEntry>,
    logger: Logger,
): List<SyncOperation> {
    val asked = filterIsInstance<SyncOperation.DeleteLocal>().associateBy {
        RemoteDeletion(kind = it.key.kind, name = it.key.name, expectedRevision = index[it.key]?.remoteRevision)
    }
    if (asked.isEmpty()) return this
    val held = try {
        provider.stillHolds(asked.keys.toList())
    } catch (exception: Exception) {
        if (exception is CancellationException || exception is SyncRunEndingException) throw exception
        logger.log("Sync: could not ask the folder about ${asked.size} files its listing left out, so none is deleted here: ${exception.message}")
        asked.keys
    }
    val kept = held.mapNotNullTo(mutableSetOf()) { asked[it] }
    if (kept.isEmpty()) return this
    logger.log("Sync: the folder still holds ${kept.size} files its listing left out, kept here until a listing names them")
    return filterNot { it in kept }
}
