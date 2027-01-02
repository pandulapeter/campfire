/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveFile
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveRequest
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.StaleTrash
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * What Google Drive did on its own in the spikes (S6), drawn from [random] request by request, for any device's request:
 * - a listing of a folder's live files still shows a file trashed in the last few seconds of Drive's time (1–8 s, now
 *   and then 30 s) three times in four, as [staleTrashShows] says, the same for a whole Drive, as either flavour may be
 *   Drive's: every listing of a call, the looks again inside one included;
 * - the search for a folder by its mark misses a folder made in the last 30 s, one folder in four;
 * - a song, a setlist, a folder document, or a shared copy now and then has no checksum, as Drive leaves it out for
 *   some files (see [CHECKSUMS_MISSED_ON_CONTENT_FILES] for the pictures and attachments).
 *
 * Bounded by Drive's time ([FakeDrive.elapsed]) rather than by writes, so a quiet folder never shows a trash minutes
 * old: the lag the overlay is there for, never more than was measured.
 */
internal class DriveMeasuredFaults(private val drive: FakeDrive, private val random: Random) {

    val staleTrashShows = StaleTrash.entries.random(random)

    /**
     * How many writes Drive had taken as its time moved on to each moment, oldest first: Drive's time stands still
     * between two, so every write between them was made at the earlier one.
     */
    private val timeline = ArrayDeque(listOf(drive.elapsed to drive.startPageToken))
    private var changesSeen = 0
    private val known = hashSetOf<String>()
    private val missedUntil = mutableMapOf<String, Duration>()

    /** Drive's time moved on: what was written until now is that much older. */
    fun onElapsed() {
        timeline += drive.elapsed to drive.startPageToken
        while (drive.elapsed - timeline.first().first > LONGEST_LAG) timeline.removeFirst()
    }

    /** Sets the Drive's knobs for [request], which lands next. */
    fun before(request: FakeDriveRequest) {
        noteNewFiles()
        drive.staleTrashShows = staleTrashShows
        val isListingOfLiveFiles = request.method == "GET" && request.path.endsWith("/files") && request.parameters["q"].orEmpty().let {
            " in parents" in it && "trashed = false" in it
        }
        drive.trashListingLag = if (isListingOfLiveFiles && random.nextInt(4) != 0) writesWithin(lag()) else 0
        drive.missedBySearch.clear()
        missedUntil.filterValues { it > drive.elapsed }.keys.let(drive.missedBySearch::addAll)
    }

    private fun lag() = if (random.nextInt(16) == 0) LONGEST_LAG else (1 + random.nextInt(8)).seconds

    /** How many of Drive's writes are younger than [lag], all of them made in the moment Drive is at now included. */
    private fun writesWithin(lag: Duration): Int {
        val since = timeline.firstOrNull { drive.elapsed - it.first < lag }?.second ?: drive.startPageToken
        return (drive.startPageToken - since).coerceIn(0, FakeDrive.MAXIMUM_LAG)
    }

    private fun noteNewFiles() {
        drive.changesFrom(changesSeen).forEach { (id, file) ->
            if (file == null || !known.add(id)) return@forEach
            when {
                file.isFolder -> if (random.nextInt(4) == 0) missedUntil[id] = drive.elapsed + SEARCH_LAG
                random.nextInt(16) == 0 && (CHECKSUMS_MISSED_ON_CONTENT_FILES || !isContentFile(file)) -> drive.withoutChecksum += id
            }
        }
        changesSeen = drive.startPageToken
    }

    private fun isContentFile(file: FakeDriveFile) =
        file.parents.any { drive.file(it)?.appProperties?.get(FakeDrive.CAMPFIRE_MARK) in CONTENT_FOLDERS }

    private companion object {
        val LONGEST_LAG = 30.seconds
        val SEARCH_LAG = 30.seconds
        val CONTENT_FOLDERS = setOf(LibraryCollections.FILES.id, LibraryCollections.NOTE_PICTURES.id)

        /**
         * Off: a picture or an attachment Drive gives no checksum for is never found damaged from the listing, and the
         * engine leaves a damaged folder copy where either side cannot say its hash (`ImageTransfers.settleWithCopyHere`),
         * so devices holding it intact settle beside a folder that holds other bytes, which the simulation's settled
         * library forbids. Drive gives every binary file a checksum (S7); turning this on asks the engine that question.
         */
        const val CHECKSUMS_MISSED_ON_CONTENT_FILES = false
    }
}
