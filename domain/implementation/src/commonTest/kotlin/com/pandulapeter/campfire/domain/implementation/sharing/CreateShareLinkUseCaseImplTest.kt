/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sharing

import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.implementation.SharedLinksRepositoryStub
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CreateShareLinkUseCaseImplTest {

    @Test
    fun `an item already shared answers its link without sharing it again`() = runTest {
        val existing = share(fileName = "Gig.setlist.json")
        val repository = FakeSharedLinksRepository(afterRefresh = listOf(existing))

        val result = CreateShareLinkUseCaseImpl(repository).invoke(SharedLinkKind.SETLIST, "gig.setlist.json", "Gig")

        assertEquals(CreateShareResult.Shared(existing), result)
        assertNull(repository.shared)
    }

    @Test
    fun `an item whose share lost its copy is shared anew`() = runTest {
        val repository = FakeSharedLinksRepository(afterRefresh = listOf(share(fileName = "gig.setlist.json", state = ShareState.COPY_MISSING)))

        CreateShareLinkUseCaseImpl(repository).invoke(SharedLinkKind.SETLIST, "gig.setlist.json", "Gig")

        assertEquals(Triple(SharedLinkKind.SETLIST, "gig.setlist.json", "Gig"), repository.shared)
    }

    @Test
    fun `what the share answers is answered - a missing item and a copy too large included`() = runTest {
        listOf(CreateShareResult.Missing, CreateShareResult.TooLarge, CreateShareResult.Failed(SharingFailure.UNKNOWN)).forEach { answer ->
            val result = CreateShareLinkUseCaseImpl(FakeSharedLinksRepository(answer = answer)).invoke(SharedLinkKind.SONG, "song.cho", "Song")

            assertEquals(answer, result)
        }
    }

    @Test
    fun `a list that cannot be read stops the share before anything is shared`() = runTest {
        val repository = FakeSharedLinksRepository(refreshFailure = SharingFailure.NETWORK)

        val result = CreateShareLinkUseCaseImpl(repository).invoke(SharedLinkKind.SONG, "song.cho", "Song")

        assertEquals(CreateShareResult.Failed(SharingFailure.NETWORK), result)
        assertNull(repository.shared)
    }

    @Test
    fun `an item another device shared with its drawings is answered without them where they are to be left out`() = runTest {
        val existing = share(fileName = "song.cho")
        val listed = FakeSharedLinksRepository(afterRefresh = listOf(existing))
        val foundWhileAdding = FakeSharedLinksRepository(answer = CreateShareResult.Shared(existing))

        listOf(listed, foundWhileAdding).forEach { repository ->
            val result = CreateShareLinkUseCaseImpl(repository).invoke(existing.kind, "song.cho", "Song", includesDrawings = false)

            assertEquals(CreateShareResult.Shared(existing.copy(includesDrawings = false)), result)
            assertEquals(listOf(existing.shareId to false), repository.drawingChanges)
        }
        listed.drawingsFailure = SharingFailure.NETWORK
        assertEquals(CreateShareResult.Failed(SharingFailure.NETWORK), CreateShareLinkUseCaseImpl(listed).invoke(existing.kind, "song.cho", "Song", includesDrawings = false))
    }

    @Test
    fun `an item shared without its drawings keeps leaving them out`() = runTest {
        val existing = share(fileName = "song.cho").copy(includesDrawings = false)
        val repository = FakeSharedLinksRepository(afterRefresh = listOf(existing))

        assertEquals(CreateShareResult.Shared(existing), CreateShareLinkUseCaseImpl(repository).invoke(existing.kind, "song.cho", "Song", includesDrawings = true))
        assertEquals(emptyList(), repository.drawingChanges)
    }

    private fun share(fileName: String, state: ShareState = ShareState.OK) = Share(
        shareId = "aaaaaaaaaaaaaaaa",
        kind = SharedLinkKind.SETLIST,
        fileName = fileName,
        title = "Gig",
        link = ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SETLIST,
            shareId = "aaaaaaaaaaaaaaaa",
            parts = listOf("f", "k"),
            title = "Gig",
        )!!,
        sharedAt = null,
        state = state,
    )

    /** Shows [afterRefresh] once refreshed, and keeps what it was asked to share, answering [answer]. */
    private class FakeSharedLinksRepository(
        private val afterRefresh: List<Share> = emptyList(),
        private val refreshFailure: SharingFailure? = null,
        private val answer: CreateShareResult = CreateShareResult.Failed(SharingFailure.UNKNOWN),
    ) : SharedLinksRepositoryStub() {

        override val shares = MutableStateFlow(emptyList<Share>())
        var shared: Triple<SharedLinkKind, String, String>? = null

        override suspend fun refresh() = refreshFailure.also { if (it == null) shares.value = afterRefresh }

        /** What each share was asked to change its drawings to, and what the answer is. */
        val drawingChanges = mutableListOf<Pair<String, Boolean>>()
        var drawingsFailure: SharingFailure? = null

        override suspend fun share(kind: SharedLinkKind, fileName: String, title: String, includesDrawings: Boolean): CreateShareResult {
            shared = Triple(kind, fileName, title)
            return answer
        }

        override suspend fun setDrawingsIncluded(shareId: String, isIncluded: Boolean): SharingFailure? {
            drawingChanges += shareId to isIncluded
            return drawingsFailure
        }
    }
}
