/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.importing.sharedLinkChoices
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.ui.firstRun.DemoLibrary
import kotlinx.coroutines.CompletableDeferred

/**
 * One batch in the import queue ([ImportWork.queue]), as [ImportController] takes it.
 *
 * @param source Emptied once a preparation has succeeded: the plan carries everything the rest of the import needs,
 *   while the request lives for as long as the review does. Kept while a preparation failed, for Try again, and an
 *   address that was downloaded becomes the file it downloaded (a shared link keeps it beside the link), so a read that
 *   failed is not downloaded again.
 * @param shouldAnnounceResult False for the import nobody asked for: the demo library planted on a first run is
 *   the library the user is about to be shown, and a snackbar or a result counting the files of it would be the app
 *   reporting on something that, as far as anyone can tell, simply came with it.
 * @param shouldOpenSong True for files the system handed over, for an address, and for a shared link, see [ImportController.importFiles].
 * @param shouldReview False for the demo library, whose contents are known and asked for by name: it is written at
 *   once, and only a name it finds taken puts the import screen up.
 * @param isDemoLibrary The files are [DemoLibrary]'s, and what of them is written is remembered for sync.
 * @param isNewSongFromText True for a text pasted, dropped, or shared as a new song: where it turns out to be one song
 *   the library does not hold, nothing is written and the editor opens on it instead (see [newSongOf]); one the
 *   library holds is opened; anything else - a songbook pasted whole - is the import it would be as a file.
 * @param suggestion The title and artist a shared text's subject suggests, which the editor opened on it fills in for
 *   what the text does not declare; a page read by its address that came with none takes its own title (`ImportWork`).
 * @param sharedLinkKey The `importKey` of the shared link the batch is, kept past [source] being emptied: what the import
 *   writes under its own names is remembered for it, see [sharedLinkChoices].
 * @param isOffer A file of Campfire's own website that a button of the app offers by name. It is reported like any
 *   import while it downloads, but written without a review unless there is something to ask, see [isReviewNeeded].
 * @param isHeldBySender Whether whoever sent the batch keeps it until it is [settled] and offers it again at the next
 *   start, as the iOS share extension's inbox does, so that nothing is lost should the process end before then.
 * @property settled Completed once what the batch brought is safe or let go of, see [ImportBatches.handedOver].
 */
class ImportRequest(
    var source: ImportSource,
    val shouldAnnounceResult: Boolean = true,
    val shouldOpenSong: Boolean = false,
    val shouldReview: Boolean = true,
    val isDemoLibrary: Boolean = false,
    val isNewSongFromText: Boolean = false,
    var suggestion: PageTitle? = null,
    val sharedLinkKey: String? = null,
    val isOffer: Boolean = false,
    val isHeldBySender: Boolean = false,
    val settled: CompletableDeferred<Unit> = CompletableDeferred(),
) {

    /** Whether the import screen shows what became of the batch, see [ImportBatches.outcomeShown]. */
    var isOutcomeShown = false

    /** Whether the batch would be lost, and nobody told, were the process to end now. The demo library is the app's own. */
    val isAtRisk get() = !settled.isCompleted && !isHeldBySender && !isDemoLibrary && !isOutcomeShown

    /**
     * Every staged file the batch was read from or planned with (a received or downloaded archive, and the pictures and
     * attachments unpacked from it), whose staging requests are deleted once the batch has settled for good
     * ([ImportBatches.finished]), never before: Try again reads the same staged archive.
     */
    val stagedFiles = mutableSetOf<StagedFile>()

    /**
     * Whether the import screen went up for a text's editor to take its place, set as the batch is first read: a text read
     * with the songs switched off, which the screen is up for, still ends in its review should the switch come on meanwhile.
     */
    var isReadForEditor = false

    /**
     * What of [source] was staged, kept once [source] is emptied after a successful preparation: an Import that finds a
     * staged file gone fails before writing anything, and Try again reads this again.
     */
    private var stagedSource: ImportSource? = null

    /**
     * Whether [plan] is put to the user before it is written: always, but for the demo library and an [isOffer], whose
     * contents are known and were asked for by name. Those are reviewed only over a name already taken, and an offer also
     * where a file of it could not be read or the songs are switched off, which the review warns about.
     */
    fun isReviewNeeded(plan: ImportPlan, areSongsEnabled: Boolean) = plan.hasConflicts ||
        shouldReview && !(isOffer && areSongsEnabled && plan.skippedFiles.isEmpty())

    /**
     * The link in somebody's cloud folder the batch is, which could be followed rather than imported: known once [source]
     * is emptied, and null for any other batch, the website's own files included.
     */
    val followableLink get() = (stagedSource as? ImportSource.SharedLink)?.link as? SharedLink.CloudCopy

    /** The copy [followableLink] brought, there until the batch is finished. */
    val stagedSharedCopy get() = (stagedSource as? ImportSource.SharedLink)?.file?.staged

    /**
     * Whether this is more files for the review [report] is rather than an import of its own: not while that review is
     * being written or is the demo library's, and never the demo library or a text that may be one new song for the editor.
     * The preview of one song is joined too, turning into the review of both, see [ImportReportState.bringReviewToFront].
     */
    fun canJoin(report: ImportReport?) = report is ImportReport.Review && !report.isDemoLibrary && !isDemoLibrary && !isNewSongFromText && shouldAnnounceResult

    /** Empties [source] once its plan is made, keeping what of it was staged ([stagedSource]). */
    fun forgetSource() {
        stagedSource = source.stagedPart
        source = ImportSource.Files(emptyList())
    }

    /**
     * The batches read to join this one's review ([joinReviewOf]): written with it, and read again with it by Try again
     * ([readAgainAfter]).
     */
    private val joined = mutableListOf<ImportRequest>()

    /** The batches the review of this one is about. */
    val withJoined get() = listOf(this) + joined

    /**
     * Empties [source] once this batch's plan was added to the review of [lead] (`ImportController.addToReview`), and
     * makes it one of [lead]'s [joined]: Try again after an Import that finds a staged file gone reads it again too.
     */
    fun joinReviewOf(lead: ImportRequest?) {
        forgetSource()
        lead?.joined?.add(this)
    }

    /**
     * The batches that had joined this one's review, let go of for Try again to send back into the queue once the review is
     * up again, which adds them to it as it did the first time. They have not arrived again: they are still counted, and
     * finished with the batch they joined.
     */
    fun takeJoined(): List<ImportRequest> = joined.toList().also { joined.clear() }

    /**
     * The batch whose Try again reads again what of this one and of every batch [joined] to its review was staged, after
     * an Import that threw [exception], or null where the failure is not that: nothing was written, and the plan names a
     * staged file that is gone ([StagedFileMissingException]), so reading again what is still staged is the one way back.
     * The first batch that staged anything leads, the rest becoming its [joined] for Try again to add to its review again;
     * a batch read whole into memory has nothing left to read, its bytes gone with its forgotten [source].
     */
    fun readAgainAfter(exception: Exception): ImportRequest? {
        if (exception !is StagedFileMissingException) return null
        val batches = withJoined.filter { it.stagedSource != null }
        joined.clear()
        val lead = batches.firstOrNull() ?: return null
        batches.forEach { batch -> batch.source = checkNotNull(batch.stagedSource) }
        lead.joined += batches.drop(1)
        return lead
    }
}
