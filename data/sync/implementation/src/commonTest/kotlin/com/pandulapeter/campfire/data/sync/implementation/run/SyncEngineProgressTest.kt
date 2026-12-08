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

import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.librarySongs
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** What a run reports while the folder takes its time: a batch of remote deletions, and the absences it confirms. */
class SyncEngineProgressTest {

    @Test
    fun `the count moves as remote deletions land rather than when the batch ends`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library.filterKeys { it !in (1..4).map(::song) })
        val provider = FakeSyncProvider(files = library)
        val reported = mutableListOf<SyncProgress>()
        var seenMidway: SyncProgress? = null
        provider.deletionPause = FakeSyncProvider.DeletionPause(after = { 2 }, during = { seenMidway = reported.last() })

        assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library), onProgress = { reported += it }))

        assertEquals(SyncProgress(completed = 2, total = 4), seenMidway)
        assertEquals(SyncProgress(completed = 4, total = 4), reported.last())
        assertTrue(reported.zipWithNext().all { (before, after) -> after.total != before.total || after.completed >= before.completed })
    }

    @Test
    fun `absences the folder is asked about are counted before the run prepares again`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library - song(1) - song(2) - song(3), confirmsAbsences = true)
        val reported = mutableListOf<SyncProgress>()

        synchronize(local, provider, syncedIndexOf(library), deletionPolicy = SyncDeletionPolicy.DELETE_LOCALLY, onProgress = { reported += it })

        val checking = reported.filter { it.isChecking }
        assertEquals(SyncProgress(completed = 0, total = 3, isChecking = true), checking.first())
        assertEquals(SyncProgress(completed = 3, total = 3, isChecking = true), checking.last())
        assertEquals(SyncProgress(), reported[reported.indexOf(checking.last()) + 1])
    }

    @Test
    fun `a provider whose listings are whole shows no checking`() = runTest {
        val library = librarySongs(10)
        val reported = mutableListOf<SyncProgress>()

        synchronize(
            FakeLibraryFileLocalSource(files = library),
            FakeSyncProvider(files = library - song(1)),
            syncedIndexOf(library),
            onProgress = { reported += it },
        )

        assertTrue(reported.none { it.isChecking })
    }
}
