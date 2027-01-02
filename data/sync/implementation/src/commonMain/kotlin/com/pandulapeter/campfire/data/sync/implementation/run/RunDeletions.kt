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

import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation

/**
 * The documents a run's passes planned to delete on each side, and every one their indexes knew, by folded
 * name, so that [DeletionGuard] judges the run rather than the pass. A second pass happens exactly when another
 * device writes during the run, and that device may be deleting too: judged alone, each pass may delete less than half
 * of what it starts from while the two together delete most of the library. A pass is judged by what it and the passes
 * before it deleted, out of everything any of them knew, which is never more lenient than judging the pass alone.
 */
internal class RunDeletions {

    private val known = mutableSetOf<SyncKey>()
    private val local = mutableSetOf<SyncKey>()
    private val remote = mutableSetOf<SyncKey>()

    /**
     * The question to ask before [plan], whose pass knew [knownKeys], moves; what it plans counts from then on.
     * [answeredQuestion] is the one [policy] answers, see [DeletionGuard.check].
     */
    fun check(
        plan: List<SyncOperation>,
        knownKeys: Set<SyncKey>,
        isLocalFolderLost: Boolean,
        policy: SyncDeletionPolicy,
        answeredQuestion: SyncEngine.Result.DeletionsNeedConfirmation?,
    ): SyncEngine.Result.DeletionsNeedConfirmation? {
        known += knownKeys.filter { it.kind.isDocument }.map { it.folded() }
        plan.filter { it.key.kind.isDocument }.forEach { operation ->
            when (operation) {
                is SyncOperation.DeleteLocal -> if (operation.plantedHash == null) local += operation.key.folded()
                is SyncOperation.DeleteRemote -> remote += operation.key.folded()
                else -> Unit
            }
        }
        return DeletionGuard.check(
            localByCollection = local.groupingBy { it.kind }.eachCount(),
            remoteByCollection = remote.groupingBy { it.kind }.eachCount(),
            indexSizeByCollection = known.groupingBy { it.kind }.eachCount(),
            isLocalFolderLost = isLocalFolderLost,
            policy = policy,
            answeredQuestion = answeredQuestion,
        )
    }
}

/**
 * What of this plan goes though the deletions in the folder wait for an answer, because this run carries out the one about this
 * device. Where the index remembers the question ([isRemembered], a missing folder) that is everything else. Any other question is
 * remembered by nothing but what raised it, the proportion deleted or a library with no document left, so only what the answer
 * asks for goes: the deletions here, and the uploads of documents among [knownKeys] and of the files they name. Anything that
 * brings a document here or is new to the index waits, or a later run would delete the rest unasked.
 */
internal fun List<SyncOperation>.besideQuestionAboutFolder(knownKeys: Set<SyncKey>, isRemembered: Boolean) = filter { operation ->
    when (operation) {
        is SyncOperation.DeleteRemote -> false
        is SyncOperation.DeleteLocal -> true
        is SyncOperation.Upload -> isRemembered || !operation.key.kind.isDocument || operation.key in knownKeys
        else -> isRemembered
    }
}
