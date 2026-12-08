/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * This process's own recent writes, laid over every listing: Drive's listing may still show a file trashed seconds ago
 * (149 of 200 trials, for up to 8 s) or leave out one moved (twice for over 30 s), and `SyncFolder.list` promises
 * never to be older than what this device last wrote. A file created or renamed here that a listing lacks, or shows
 * otherwise, is read by id instead; one trashed here is dropped. Ten minutes, far past any lag measured.
 */
internal class DriveOverlay(private val timeSource: TimeSource.WithComparableMarks) {

    private val mutex = Mutex()
    private val entries = LinkedHashMap<String, Entry>()

    suspend fun written(role: DriveRole, file: DriveFile) = record(Entry(role = role, id = file.id, written = file, time = timeSource.markNow()))

    suspend fun trashed(role: DriveRole, id: String) = record(Entry(role = role, id = id, written = null, time = timeSource.markNow()))

    /** Every write of the last [WINDOW], the latest per file. */
    suspend fun recent(): List<Entry> = mutex.withLock {
        entries.values.removeAll { it.time.elapsedNow() > WINDOW }
        entries.values.toList()
    }

    /** Forgets every write: another account's folder is not this one's. */
    suspend fun forget() = mutex.withLock { entries.clear() }

    private suspend fun record(entry: Entry) = mutex.withLock {
        entries.remove(entry.id)
        entries[entry.id] = entry
    }

    /** A write: [written] is the file as this process left it, null for one it trashed. */
    class Entry(
        val role: DriveRole,
        val id: String,
        val written: DriveFile?,
        val time: ComparableTimeMark,
    )

    private companion object {
        val WINDOW = 10.minutes
    }
}
