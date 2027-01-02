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

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.sync.implementation.MARGINALIA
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
        val index = mapOf(LibraryCollections.SONGS to 10, LibraryCollections.STYLES to 12)

        assertEquals(question(10, 22, SyncDeletionDirection.LOCAL), check(local = mapOf(LibraryCollections.SONGS to 10), index = index))
        assertEquals(question(10, 22, SyncDeletionDirection.REMOTE), check(remote = mapOf(LibraryCollections.SONGS to 10), index = index))
    }

    @Test
    fun `all of a collection of fewer than five goes ahead`() {
        val index = mapOf(LibraryCollections.SONGS to 20, LibraryCollections.STYLES to 4)

        assertNull(check(local = mapOf(LibraryCollections.STYLES to 4), index = index))
        assertNull(check(remote = mapOf(LibraryCollections.STYLES to 4), index = index))
    }

    @Test
    fun `six of ten styles beside many songs ask`() {
        val index = mapOf(LibraryCollections.SONGS to 30, LibraryCollections.STYLES to 10)

        assertEquals(question(6, 40, SyncDeletionDirection.LOCAL), check(local = mapOf(LibraryCollections.STYLES to 6), index = index))
        assertNull(check(local = mapOf(LibraryCollections.STYLES to 5), index = index))
    }

    @Test
    fun `documents that do not count as the library never hide that all of it goes`() {
        val index = mapOf(LibraryCollections.SONGS to 4, MARGINALIA to 9)

        assertEquals(question(4, 13, SyncDeletionDirection.LOCAL), check(local = mapOf(LibraryCollections.SONGS to 4), index = index))
        assertEquals(question(4, 13, SyncDeletionDirection.REMOTE), check(remote = mapOf(LibraryCollections.SONGS to 4), index = index))
        assertNull(check(local = mapOf(LibraryCollections.SONGS to 3, MARGINALIA to 4), index = index))
    }

    @Test
    fun `documents that do not count as the library are judged as a whole of their own`() {
        val index = mapOf(LibraryCollections.SONGS to 30, MARGINALIA to 3)

        assertEquals(question(3, 33, SyncDeletionDirection.LOCAL), check(local = mapOf(MARGINALIA to 3), index = index))
        assertEquals(question(3, 33, SyncDeletionDirection.REMOTE), check(remote = mapOf(MARGINALIA to 3), index = index))
        assertNull(check(local = mapOf(MARGINALIA to 2), index = index))
    }

    @Test
    fun `an answer to delete carries out up to ten or a tenth more than its question showed`() {
        val shown = question(20, 40, SyncDeletionDirection.LOCAL)
        val many = question(200, 400, SyncDeletionDirection.REMOTE)

        assertNull(check(localDeletions = 30, total = 40, policy = SyncDeletionPolicy.DELETE_LOCALLY, answeredQuestion = shown))
        assertEquals(
            question(31, 40, SyncDeletionDirection.LOCAL),
            check(localDeletions = 31, total = 40, policy = SyncDeletionPolicy.DELETE_LOCALLY, answeredQuestion = shown),
        )
        assertNull(check(remoteDeletions = 220, total = 400, policy = SyncDeletionPolicy.DELETE_REMOTELY, answeredQuestion = many))
        assertEquals(
            question(221, 400, SyncDeletionDirection.REMOTE),
            check(remoteDeletions = 221, total = 400, policy = SyncDeletionPolicy.DELETE_REMOTELY, answeredQuestion = many),
        )
    }

    @Test
    fun `an answer to keep or one given unasked waives its direction whatever the count`() {
        val shown = question(6, 40, SyncDeletionDirection.LOCAL)

        assertNull(check(localDeletions = 40, total = 40, policy = SyncDeletionPolicy.KEEP_AND_UPLOAD, answeredQuestion = shown))
        assertNull(check(localDeletions = 40, total = 40, policy = SyncDeletionPolicy.DELETE_LOCALLY))
        assertNull(check(remoteDeletions = 40, total = 40, policy = SyncDeletionPolicy.DELETE_REMOTELY, answeredQuestion = shown))
    }

    /** Deletions of songs alone, out of an index of songs alone, where the rule for one collection is the whole one's. */
    private fun check(
        localDeletions: Int = 0,
        remoteDeletions: Int = 0,
        total: Int,
        isLocalFolderLost: Boolean = false,
        policy: SyncDeletionPolicy = SyncDeletionPolicy.ASK,
        answeredQuestion: SyncEngine.Result.DeletionsNeedConfirmation? = null,
    ) = check(
        local = mapOf(LibraryCollections.SONGS to localDeletions),
        remote = mapOf(LibraryCollections.SONGS to remoteDeletions),
        index = mapOf(LibraryCollections.SONGS to total),
        isLocalFolderLost = isLocalFolderLost,
        policy = policy,
        answeredQuestion = answeredQuestion,
    )

    private fun check(
        local: Map<SyncCollection, Int> = emptyMap(),
        remote: Map<SyncCollection, Int> = emptyMap(),
        index: Map<SyncCollection, Int>,
        isLocalFolderLost: Boolean = false,
        policy: SyncDeletionPolicy = SyncDeletionPolicy.ASK,
        answeredQuestion: SyncEngine.Result.DeletionsNeedConfirmation? = null,
    ) = DeletionGuard.check(
        localByCollection = local,
        remoteByCollection = remote,
        indexSizeByCollection = index,
        isLocalFolderLost = isLocalFolderLost,
        policy = policy,
        answeredQuestion = answeredQuestion,
    )

    private fun question(count: Int, total: Int, direction: SyncDeletionDirection) =
        SyncEngine.Result.DeletionsNeedConfirmation(count = count, total = total, direction = direction)
}
