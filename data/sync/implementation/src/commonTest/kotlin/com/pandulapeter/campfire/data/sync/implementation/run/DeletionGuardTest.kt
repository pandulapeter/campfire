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

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeletionGuardTest {

    @Test
    fun `four local deletions of eight go ahead`() {
        assertNull(check(localDeletions = 4, total = 8))
    }

    @Test
    fun `five local deletions of nine ask`() {
        assertEquals(question(5, 9, SyncDeletionDirection.LOCAL), check(localDeletions = 5, total = 9))
    }

    @Test
    fun `tidying up most of a small library goes ahead`() {
        assertNull(check(localDeletions = 4, total = 6))
        assertNull(check(remoteDeletions = 4, total = 6))
    }

    @Test
    fun `exactly half is not more than half`() {
        assertNull(check(localDeletions = 5, total = 10))
    }

    @Test
    fun `the whole index asks however small it is`() {
        assertEquals(question(3, 3, SyncDeletionDirection.LOCAL), check(localDeletions = 3, total = 3))
    }

    @Test
    fun `no deletions and no index go ahead`() {
        assertNull(check(total = 8))
        assertNull(check(localDeletions = 3, remoteDeletions = 3, total = 0))
    }

    @Test
    fun `the cloud folder is guarded the same way`() {
        assertNull(check(remoteDeletions = 4, total = 8))
        assertEquals(question(5, 9, SyncDeletionDirection.REMOTE), check(remoteDeletions = 5, total = 9))
        assertNull(check(remoteDeletions = 5, total = 10))
        assertEquals(question(3, 3, SyncDeletionDirection.REMOTE), check(remoteDeletions = 3, total = 3))
    }

    @Test
    fun `an empty library folder asks before a single remote deletion`() {
        assertEquals(
            question(1, 20, SyncDeletionDirection.REMOTE),
            check(remoteDeletions = 1, total = 20, isLocalFolderLost = true),
        )
    }

    @Test
    fun `an empty library folder with nothing to delete in the cloud goes ahead`() {
        assertNull(check(total = 20, isLocalFolderLost = true))
    }

    @Test
    fun `this device is asked about first`() {
        assertEquals(question(6, 10, SyncDeletionDirection.LOCAL), check(localDeletions = 6, remoteDeletions = 6, total = 10))
    }

    @Test
    fun `an answer waives the guard of its own direction only`() {
        assertEquals(
            question(6, 10, SyncDeletionDirection.REMOTE),
            check(localDeletions = 6, remoteDeletions = 6, total = 10, policy = SyncDeletionPolicy.DELETE_LOCALLY),
        )
        assertEquals(
            question(6, 10, SyncDeletionDirection.LOCAL),
            check(localDeletions = 6, remoteDeletions = 6, total = 10, policy = SyncDeletionPolicy.KEEP_AND_DOWNLOAD),
        )
        assertNull(check(remoteDeletions = 6, total = 10, policy = SyncDeletionPolicy.KEEP_AND_DOWNLOAD))
        assertNull(check(localDeletions = 6, total = 10, policy = SyncDeletionPolicy.DELETE_LOCALLY))
    }

    @Test
    fun `most of one collection beside a larger one asks on either side`() {
        val index = mapOf(LibraryCollections.SONGS to 10, LibraryCollections.GROOVES to 12)

        assertEquals(question(10, 22, SyncDeletionDirection.LOCAL), check(local = mapOf(LibraryCollections.SONGS to 10), index = index))
        assertEquals(question(10, 22, SyncDeletionDirection.REMOTE), check(remote = mapOf(LibraryCollections.SONGS to 10), index = index))
    }

    @Test
    fun `all of a collection of fewer than five goes ahead`() {
        val index = mapOf(LibraryCollections.SONGS to 20, LibraryCollections.GROOVES to 4)

        assertNull(check(local = mapOf(LibraryCollections.GROOVES to 4), index = index))
        assertNull(check(remote = mapOf(LibraryCollections.GROOVES to 4), index = index))
    }

    @Test
    fun `six of ten grooves beside many songs ask`() {
        val index = mapOf(LibraryCollections.SONGS to 30, LibraryCollections.GROOVES to 10)

        assertEquals(question(6, 40, SyncDeletionDirection.LOCAL), check(local = mapOf(LibraryCollections.GROOVES to 6), index = index))
        assertNull(check(local = mapOf(LibraryCollections.GROOVES to 5), index = index))
    }

    /** Deletions of songs alone, out of an index of songs alone, where the rule for one collection is the whole one's. */
    private fun check(
        localDeletions: Int = 0,
        remoteDeletions: Int = 0,
        total: Int,
        isLocalFolderLost: Boolean = false,
        policy: SyncDeletionPolicy = SyncDeletionPolicy.ASK,
    ) = check(
        local = mapOf(LibraryCollections.SONGS to localDeletions),
        remote = mapOf(LibraryCollections.SONGS to remoteDeletions),
        index = mapOf(LibraryCollections.SONGS to total),
        isLocalFolderLost = isLocalFolderLost,
        policy = policy,
    )

    private fun check(
        local: Map<SyncCollection, Int> = emptyMap(),
        remote: Map<SyncCollection, Int> = emptyMap(),
        index: Map<SyncCollection, Int>,
        isLocalFolderLost: Boolean = false,
        policy: SyncDeletionPolicy = SyncDeletionPolicy.ASK,
    ) = DeletionGuard.check(
        localDeletions = local.values.sum(),
        remoteDeletions = remote.values.sum(),
        indexSize = index.values.sum(),
        localByCollection = local,
        remoteByCollection = remote,
        indexSizeByCollection = index,
        isLocalFolderLost = isLocalFolderLost,
        policy = policy,
    )

    private fun question(count: Int, total: Int, direction: SyncDeletionDirection) =
        SyncEngine.Result.DeletionsNeedConfirmation(count = count, total = total, direction = direction)
}
