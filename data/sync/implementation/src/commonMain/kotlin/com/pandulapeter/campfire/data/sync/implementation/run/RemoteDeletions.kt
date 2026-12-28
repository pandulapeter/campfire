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

import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRunEndingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine.OperationOutcome
import kotlinx.coroutines.CancellationException

/** The deletions a pass makes in the cloud folder; [failedOutcome] is what one that could not be made comes to. */
internal class RemoteDeletions(private val failedOutcome: (key: SyncKey, reason: String?) -> OperationOutcome) {

    /**
     * All of a pass's remote deletions go to the provider in one call rather than [CONCURRENT_TRANSFERS] at a time:
     * another device that lists the folder while they are under way decides from what it sees gone whether to ask
     * before following, so the shorter they take, the less of a large deletion reaches it unasked (see
     * [SyncFolder.delete]). What ends a run ends it here too; anything else fails the files it was about. [onFinished]
     * is the provider's count of deletions finished, for the progress alone.
     */
    suspend fun delete(
        pass: SyncPass,
        operations: List<SyncOperation.DeleteRemote>,
        onFinished: suspend (count: Int) -> Unit,
    ): List<Pair<SyncOperation, OperationOutcome>> {
        val deletions = operations.associateBy { RemoteDeletion(kind = it.key.kind, name = it.key.name, expectedRevision = it.revision) }
        val failures = try {
            pass.run.provider.delete(deletions.keys.toList(), onFinished)
        } catch (exception: Exception) {
            if (exception.endsTheRun) throw exception
            deletions.keys.associateWith { exception.message.orEmpty() }
        }
        return deletions.map { (deletion, operation) ->
            operation to when (val reason = failures[deletion]) {
                null -> OperationOutcome(removals = setOf(operation.key), summary = SyncSummary(deletedRemotely = 1))
                else -> failedOutcome(operation.key, reason)
            }
        }
    }
}

/**
 * Whether this ends the whole run rather than failing one file. A stopped run is not a file that failed: caught as
 * one, a cancellation would fill the log with a line per file still in flight and hide whatever actually ended the
 * run. The other three say something about every file after this one as well.
 */
internal val Exception.endsTheRun
    get() = this is CancellationException || this is SyncRunEndingException
