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
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy

/** The one thing between a vanished library or cloud folder and a run that would carry its absence out faithfully. */
internal object DeletionGuard {

    /** The fewest deletions on one side that can stop a run, unless they are the whole library, see [isTooManyToDeleteOutOf]. */
    const val MIN_DELETIONS_TO_ASK = 5

    /**
     * The question to ask before the [localByCollection] documents are deleted here and the [remoteByCollection] in the
     * folder, out of the [indexSizeByCollection] the index knows, or null where they may go. The counts are given rather
     * than read from a plan, so that a run's later pass counts what its earlier ones deleted ([RunDeletions]); content files are not among them,
     * since they follow the documents that name them, and a question about deleting much of a library counts what the
     * user keeps: a song with three photos is one song.
     *
     * A side is also due where its deletions are too many of one document collection, so that a large collection beside the
     * one emptied cannot hide it. One that does not count as the library ([SyncCollection.countsAsLibrary]) is left out of
     * the whole and judged as a whole of its own. The question still names the whole side's count and the whole index.
     *
     * This device is asked about first: it is the side the user is looking at, and the one they can still fix. An
     * answer waives only the guard it was given for, so where both sides are due there are two questions, one per run -
     * two questions about one folder are better than one answer that empties both of them. Both are due only beside a
     * missing folder, since no file is gone from both sides, and [SyncEngine] then carries out the answer about this
     * device before it returns the question about the folder.
     *
     * An answer to delete waives its direction only for about as many deletions as its question showed ([isCoveredBy]):
     * the question may have been asked while another device was still deleting, or the folder may have lost more while it
     * was open, unwatched, and the run carrying the answer out plans what is gone by then. More than that asks again, with
     * the new count. An answer to keep waives its direction whatever the count, since it deletes nothing.
     *
     * @param isLocalFolderLost Whether this device listed nothing that counts as the library, or the plan deletes in the
     *   cloud what a folder missing here held.
     * @param answeredQuestion The question [policy] answers, or null where nothing was asked (Settings' library deletion).
     */
    fun check(
        localByCollection: Map<SyncCollection, Int>,
        remoteByCollection: Map<SyncCollection, Int>,
        indexSizeByCollection: Map<SyncCollection, Int>,
        isLocalFolderLost: Boolean,
        policy: SyncDeletionPolicy,
        answeredQuestion: SyncEngine.Result.DeletionsNeedConfirmation?,
    ): SyncEngine.Result.DeletionsNeedConfirmation? {
        val localDeletions = localByCollection.values.sum()
        val remoteDeletions = remoteByCollection.values.sum()
        val indexSize = indexSizeByCollection.values.sum()
        fun Map<SyncCollection, Int>.ofTheLibrary() = filterKeys { it.countsAsLibrary }.values.sum()
        fun Map<SyncCollection, Int>.isTooMany() = ofTheLibrary().isTooManyToDeleteOutOf(indexSizeByCollection.ofTheLibrary()) ||
            any { (kind, count) ->
                val total = indexSizeByCollection[kind] ?: 0
                if (kind.countsAsLibrary) count.isTooManyOfPart(total) else count.isTooManyToDeleteOutOf(total)
            }
        fun Int.isAnswered(direction: SyncDeletionDirection, deletes: SyncDeletionPolicy) =
            policy != deletes || answeredQuestion == null || answeredQuestion.direction != direction || isCoveredBy(answeredQuestion.count)
        val waivesLocalGuard = policy.waivesLocalGuard && localDeletions.isAnswered(SyncDeletionDirection.LOCAL, SyncDeletionPolicy.DELETE_LOCALLY)
        val waivesRemoteGuard = policy.waivesRemoteGuard && remoteDeletions.isAnswered(SyncDeletionDirection.REMOTE, SyncDeletionPolicy.DELETE_REMOTELY)
        if (!waivesLocalGuard && indexSize > 0 && localByCollection.isTooMany()) {
            return SyncEngine.Result.DeletionsNeedConfirmation(
                count = localDeletions,
                total = indexSize,
                direction = SyncDeletionDirection.LOCAL,
            )
        }
        // A library folder that is gone rather than emptied lists as one emptied on purpose, and so does a device that
        // lost all of them. Both always ask, however few files it is about: the proportional rule below would let most
        // of a small library go without a word, or every setlist beside many songs.
        if (!waivesRemoteGuard &&
            indexSize > 0 &&
            remoteDeletions > 0 &&
            (isLocalFolderLost || remoteByCollection.isTooMany())
        ) {
            return SyncEngine.Result.DeletionsNeedConfirmation(
                count = remoteDeletions,
                total = indexSize,
                direction = SyncDeletionDirection.REMOTE,
            )
        }
        return null
    }

    /**
     * Whether a plan deletes, on one side, enough of what the last run saw that it is more likely a folder that was
     * emptied, renamed, replaced or lost than documents somebody deleted one by one - the remote folder for a deletion on
     * this device, the library folder for one in the cloud. Without this, a run would carry out such a folder's
     * absence faithfully, keeping only what had been edited since the last run - and edit-beats-deletion is exactly
     * what would make that loss quiet. More than half is the threshold, with [MIN_DELETIONS_TO_ASK] so that tidying
     * up a small library does not ask every time, except where the plan deletes everything the index knows.
     */
    internal fun Int.isTooManyToDeleteOutOf(total: Int) =
        this > 0 && (this == total || (this >= MIN_DELETIONS_TO_ASK && this * 2 > total))

    /**
     * Whether [this] many deletions are too many of a collection of [total] documents: the proportional rule of
     * [isTooManyToDeleteOutOf] alone. Its "all of it" clause stays the whole library's, since applied to one of its
     * collections it would ask every time someone deletes their only style or their two setlists.
     */
    internal fun Int.isTooManyOfPart(total: Int) = this >= MIN_DELETIONS_TO_ASK && this * 2 > total

    /**
     * Whether [this] many deletions are what a person who said yes to [shown] of them agreed to: up to
     * [ANSWER_TOLERANCE] or a tenth more, whichever is larger, so that the last few files of a deletion still going
     * elsewhere when the question was asked do not ask again, while a folder emptied further meanwhile does.
     */
    internal fun Int.isCoveredBy(shown: Int) = this <= shown + maxOf(ANSWER_TOLERANCE, shown / 10)

    /** The fewest deletions beyond what a question showed that its answer still carries out, see [isCoveredBy]. */
    const val ANSWER_TOLERANCE = 10
}
