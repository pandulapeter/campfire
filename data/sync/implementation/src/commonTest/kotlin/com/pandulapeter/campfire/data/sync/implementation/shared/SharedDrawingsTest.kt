/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.sync.implementation.Device
import com.pandulapeter.campfire.data.sync.implementation.FakeCloud
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.song
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whether a share's copy keeps what is drawn on its songs, as the sharing actions change it and the runs after them build it. */
class SharedDrawingsTest {

    private val cloud = FakeSyncProvider()

    private val testCloud = FakeCloud(cloud)

    private val device = Device(mapOf(song("song") to DRAWN.encodeToByteArray()))

    private val sharing get() = device.sharing(testCloud)

    @Test
    fun `a share made without its drawings is kept without them by every run`() = runTest {
        val share = share(includesDrawings = false)
        val revision = revisionOf(share)

        device.sync(testCloud)
        assertEquals(CLEAN_COPY, cloud.copyOf(share.shareId))
        assertEquals(revision, revisionOf(share))

        device.library.files[song("song")] = "$DRAWN, edited".encodeToByteArray()
        device.sync(testCloud)
        assertEquals("$CLEAN_COPY, edited", cloud.copyOf(share.shareId))
    }

    @Test
    fun `leaving the drawings out replaces the copy behind the same link at once`() = runTest {
        val share = share()
        device.sync(testCloud)
        assertEquals(DRAWN_COPY, cloud.copyOf(share.shareId))

        assertNull(sharing.setDrawingsIncluded(share.shareId, isIncluded = false))

        assertEquals(CLEAN_COPY, cloud.copyOf(share.shareId))
        assertEquals(listOf(share.copy(includesDrawings = false)), sharing.shares.first())
        assertEquals(setOf(share.shareId), cloud.sharedFiles.keys)
        val revision = revisionOf(share)
        device.sync(testCloud)
        assertEquals(CLEAN_COPY, cloud.copyOf(share.shareId))
        assertEquals(revision, revisionOf(share))
        assertEquals(DRAWN, device.library.files.getValue(song("song")).decodeToString())
    }

    @Test
    fun `including the drawings again has the next run put them back behind the same link`() = runTest {
        val share = share(includesDrawings = false)
        device.sync(testCloud)

        assertNull(sharing.setDrawingsIncluded(share.shareId, isIncluded = true))
        device.sync(testCloud)

        assertEquals(DRAWN_COPY, cloud.copyOf(share.shareId))
        assertEquals(listOf(share.copy(includesDrawings = true)), sharing.shares.first())
        assertNull(cloud.entryOf(share.shareId).includesDrawings)
    }

    @Test
    fun `a copy that cannot be replaced leaves the share saying it has its drawings`() = runTest {
        val share = share()
        device.sync(testCloud)
        cloud.onUploadSharedFile = { throw SyncNetworkException("offline") }

        assertEquals(SharingFailure.NETWORK, sharing.setDrawingsIncluded(share.shareId, isIncluded = false))

        assertEquals(DRAWN_COPY, cloud.copyOf(share.shareId))
        assertTrue(sharing.shares.first().single().includesDrawings)
    }

    @Test
    fun `a list that cannot be told leaves the drawings out of the copy until a run puts them back`() = runTest {
        val share = share()
        device.sync(testCloud)
        cloud.onUploadDocument = { throw SyncNetworkException("offline") }

        assertEquals(SharingFailure.NETWORK, sharing.setDrawingsIncluded(share.shareId, isIncluded = false))
        assertEquals(CLEAN_COPY, cloud.copyOf(share.shareId))
        assertTrue(sharing.shares.first().single().includesDrawings)

        cloud.onUploadDocument = {}
        device.sync(testCloud)
        assertEquals(DRAWN_COPY, cloud.copyOf(share.shareId))
    }

    @Test
    fun `a copy grown too large to share is not said to be without its drawings`() = runTest {
        val share = share()
        device.sharedContents.isOversized = true

        assertEquals(SharingFailure.TOO_LARGE, sharing.setDrawingsIncluded(share.shareId, isIncluded = false))

        assertEquals(DRAWN_COPY, cloud.copyOf(share.shareId))
        assertTrue(sharing.shares.first().single().includesDrawings)
    }

    @Test
    fun `a share stopped elsewhere while its drawings are left out comes back neither to the folder nor to the list`() = runTest {
        val share = share()
        cloud.onSharedFileWritten = {
            cloud.writeDocumentElsewhere(SharedLinksFormat.NAME, SharedLinksFormat.encode(SharedLinksDocument()).encodeToByteArray())
        }

        assertEquals(SharingFailure.UNKNOWN, sharing.setDrawingsIncluded(share.shareId, isIncluded = false))

        assertTrue(cloud.sharedFiles.isEmpty())
        assertTrue(cloud.registry().links.isEmpty())
    }

    @Test
    fun `a share whose copy is gone is not uploaded again`() = runTest {
        val share = share()
        cloud.sharedFiles.clear()

        assertEquals(SharingFailure.UNKNOWN, sharing.setDrawingsIncluded(share.shareId, isIncluded = false))

        assertFalse(share.shareId in cloud.sharedFiles)
    }

    private suspend fun share(includesDrawings: Boolean = true): Share = assertIs<CreateShareResult.Shared>(
        sharing.share(SharedLinkKind.SONG, "song.cho", "Song", includesDrawings),
    ).share.also { assertEquals(includesDrawings, it.includesDrawings) }

    private fun revisionOf(share: Share) = cloud.sharedFiles.getValue(share.shareId).second

    private companion object {
        const val DRAWN = "Song\n{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0\"}\n[C]Line"
        const val DRAWN_COPY = "[song.cho]\n$DRAWN"
        const val CLEAN_COPY = "[song.cho]\nSong\n[C]Line"
    }
}
