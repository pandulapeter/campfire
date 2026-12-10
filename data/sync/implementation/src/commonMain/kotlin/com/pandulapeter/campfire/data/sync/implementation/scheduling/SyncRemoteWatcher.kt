/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.scheduling

import com.pandulapeter.campfire.data.source.remote.api.ConnectivityMonitor
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteChanges
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.downloadFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.core.annotation.Single
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Brings another device's changes to this one while the app is in front: waits on the provider's feed of changes from
 * where the last completed run left the folder, and asks for an automatic run once something there is not this device's
 * own doing. Nothing is watched before a run has completed, nor while one is going (see [SyncRunner.watchPoint]): the
 * run that follows a change hands over a new point to watch from. A change of a document one of the [steps] owns alone
 * starts no run, which nothing it settles needs, but is handed to that step to read. Another device's deletion, and any
 * change of another device's soon after the run its previous change brought, ask for their run only once the feed is
 * quiet, see [awaitQuietFeed].
 */
@Single
internal class SyncRemoteWatcher(
    private val runner: SyncRunner,
    private val scheduler: SyncRunScheduler,
    private val connectivityMonitor: ConnectivityMonitor,
    private val folderDocument: MergedFolderDocument<*>,
    private val steps: SyncRunSteps,
    private val environment: SyncEnvironment,
) {

    /** Whether the run the latest watch point comes from is one another device's change asked for. */
    private var isFollowingFeed = false

    /** Watches until cancelled, which the caller does as the app leaves the front. */
    suspend fun watch() {
        runner.watchPoint.collectLatest { point -> if (point != null) watchFrom(point) }
    }

    private suspend fun watchFrom(point: SyncWatchPoint) {
        var cursor = point.cursor
        var failures = 0
        val sinceFeedRun = if (isFollowingFeed) environment.timeSource.markNow() else null
        isFollowingFeed = false
        environment.logger.log("Sync feed: watching")
        while (true) {
            try {
                val askedAt = environment.timeSource.markNow()
                val hasChanges = try {
                    point.folder.awaitChanges(cursor)
                } catch (exception: SyncNetworkException) {
                    // Held for a while and then lost - the far end closing a quiet poll, the call's own bound, a
                    // connection that went silent, a middlebox at its idle limit - so the link carried it, and the next
                    // poll, asked at once with the same cursor, reports whatever came meanwhile. A poll can be held this
                    // long at most once every HELD_POLL.
                    if (askedAt.elapsedNow() < HELD_POLL) throw exception
                    environment.logger.log("Sync feed: a poll held for ${askedAt.elapsedNow().inWholeSeconds}s was lost, asking again")
                    failures = 0
                    continue
                }
                if (!hasChanges) {
                    failures = 0
                    continue
                }
                val changes = point.folder.changesSince(cursor)
                // Counts and the folder's own document names only: a file's name would name the user's documents.
                environment.logger.log(
                    "Sync feed: changes after ${askedAt.elapsedNow().inWholeSeconds}s (${changes.files.size} files, " +
                        "${changes.deletedFiles.size} deletions, documents: ${changes.documents.sorted().joinToString().ifEmpty { "none" }})",
                )
                val isOtherDevices = point.hasOtherChanges(changes, ownDocuments = steps.documentNames + folderDocument.fileName) ||
                    folderDocument.fileName in changes.documents &&
                    folderDocument.isOtherThan(point.folder.downloadFolderDocument(folderDocument.fileName)?.bytes, point.syncedPreferences)
                // The run another device's change brings runs the steps itself.
                if (!isOtherDevices) {
                    steps.all
                        .filter { step -> step.documentNames.any { it in changes.documents } }
                        .forEach { it.onDocumentChanged(point.folder) }
                }
                // Moved on, and the waits started over, only once the changes are judged: a folder document's download or a step's
                // read that failed asks again about the same changes, after waits that keep growing while it fails.
                cursor = changes.cursor
                failures = 0
                if (isOtherDevices) {
                    // A change soon after the run the previous one brought is a batch under way elsewhere (an import, a
                    // first upload): followed change by change, it would be a run with a full listing for every file or two.
                    val isBurst = sinceFeedRun != null && sinceFeedRun.elapsedNow() < BURST_WINDOW
                    if (isBurst || point.hasOtherDeletions(changes)) awaitQuietFeed(point.folder, cursor, changes)
                    isFollowingFeed = true
                    scheduler.schedule(after = Duration.ZERO, reason = SyncRunScheduler.RunReason.OTHER_DEVICE)
                    return
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: SyncNetworkException) {
                // Offline, refused, or the service busy: the same cursor is asked about again once the wait is over, or as soon as the
                // device is back online, and nothing that changed meanwhile is lost by waiting.
                environment.logger.log("Could not reach the sync folder's change feed: ${exception.message}")
                if (connectivityMonitor.awaitReconnection(NETWORK_RETRY_DELAYS[minOf(failures, NETWORK_RETRY_DELAYS.lastIndex)])) {
                    environment.logger.log("Sync feed: back online, polling again")
                }
                failures++
            } catch (exception: Exception) {
                // A cursor the service no longer takes, or an answer nothing here expected: only a run's fresh listing
                // gives a cursor to go on from, and a run is also what settles whatever did change.
                environment.logger.log("Stopped watching the sync folder: ${exception.message}")
                scheduler.schedule(after = Duration.ZERO, reason = SyncRunScheduler.RunReason.FEED_LOST)
                return
            }
        }
    }

    /**
     * Holds the run another device's deletion or burst of changes asks for until a read of the feed, one every [SETTLE_TIME], finds nothing
     * more (so between one and two of them after the last change), or for [SETTLE_CAP] at most. A service deletes a batch a few files a second, minutes for a thousand, and a run at
     * every change of the feed would each plan the few deleted since the last one, which the deletion guard lets through
     * one slice after another: the whole deletion has to reach one run for its question about most of the library to be
     * asked, and a run at every change of an upload under way elsewhere would list the whole folder for every file or two
     * of it. Each wait ends in a read of the changes rather than in a poll's answer, which a service that polls on an
     * interval of its own (Drive's 30 s) or asks for a pause before the next poll would only give after the wait.
     *
     * Anything ending the watching cancels this with it: leaving the front, a disconnect, and a run starting for any other
     * reason, which clears the watch point and carries whatever had been deleted by then. A network failure here counts
     * as not quiet, and the cap still holds: the run then reports the failure itself.
     */
    private suspend fun awaitQuietFeed(folder: SyncFolder, from: String, first: RemoteChanges) {
        val startedAt = environment.timeSource.markNow()
        var cursor = from
        var files = first.files.size
        var deletions = first.deletedFiles.size
        environment.logger.log("Sync feed: changes from elsewhere, waiting for the feed to be quiet ($deletions deletions, $files files)")
        while (startedAt.elapsedNow() < SETTLE_CAP) {
            delay(minOf(SETTLE_TIME, SETTLE_CAP - startedAt.elapsedNow()))
            val changes = try {
                folder.changesSince(cursor)
            } catch (exception: SyncNetworkException) {
                environment.logger.log("Sync feed: could not read the changes while waiting for quiet: ${exception.message}")
                continue
            }
            cursor = changes.cursor
            if (changes.files.isEmpty() && changes.deletedFiles.isEmpty() && changes.documents.isEmpty()) {
                environment.logger.log("Sync feed: quiet after ${startedAt.elapsedNow().inWholeSeconds}s ($deletions deletions, $files files in all)")
                return
            }
            files += changes.files.size
            deletions += changes.deletedFiles.size
        }
        environment.logger.log("Sync feed: still changing after ${SETTLE_CAP.inWholeMinutes} min, running anyway ($deletions deletions, $files files so far)")
    }

    internal companion object {
        /**
         * How long the feed has to report nothing more before a run carries another device's deletions. Longer than the
         * providers' own waits before a rate-limited request is tried again up to the fourth try (2, 4, 8, 16 s), so the
         * device deleting being held back that long does not read as its deletion being over, and short enough that a
         * single song deleted elsewhere is gone here in well under a minute.
         */
        val SETTLE_TIME: Duration = 20.seconds

        /**
         * How long after the run another device's change brought a further change counts as part of a batch under way,
         * and waits for the feed to be quiet: longer than Google Drive's 30 s between polls and the providers' waits
         * before a rate-limited request is tried again, so that a batch still being written is not taken for a new edit,
         * and short enough that two songs edited elsewhere a while apart both arrive in seconds.
         */
        val BURST_WINDOW: Duration = 1.minutes

        /**
         * How long a deletion or a burst elsewhere holds the run at most: Dropbox took 317 s to delete 1,325 files and
         * 554 s to upload 1,050 (measured 2026-12-09), so a library several times that still reaches one run, and a run
         * past the cap carries whatever is left in a slice of its own.
         */
        val SETTLE_CAP: Duration = 15.minutes

        /**
         * The waits after the feed could not be reached, the last one repeated. The first is short: a single failure on a
         * working link - a pooled connection the far end had already closed, one 5xx of the service's - is the common one,
         * no reconnection is reported to end the wait for it, and the desktop reports none at all, so a long first wait
         * would leave another device's change unseen for that long.
         */
        private val NETWORK_RETRY_DELAYS: List<Duration> = listOf(2.seconds, 30.seconds, 1.minutes, 2.minutes, 5.minutes)

        /**
         * How long a poll has to have been open for its failure to count as the service holding it and then losing it
         * rather than as the link failing: past the 20 s connect timeout of the engines that have one, well short of the
         * minutes a quiet folder's poll is held, and short of the minute after which Safari (WebKit) drops a silent
         * request, so that a poll it drops so is held too. Such a poll is asked again at once, which can repeat at most
         * this often.
         */
        private val HELD_POLL: Duration = 45.seconds
    }
}
