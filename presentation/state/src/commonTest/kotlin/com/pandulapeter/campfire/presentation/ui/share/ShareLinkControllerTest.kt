/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.domain.api.sharing.CreateShareLinkUseCase
import com.pandulapeter.campfire.domain.api.sharing.GetPendingShareStopsUseCase
import com.pandulapeter.campfire.domain.api.sharing.GetSharedLinksUseCase
import com.pandulapeter.campfire.domain.api.sharing.LoadSharedLinksUseCase
import com.pandulapeter.campfire.domain.api.sharing.SetShareDrawingsUseCase
import com.pandulapeter.campfire.domain.api.sharing.StopSharingEverythingUseCase
import com.pandulapeter.campfire.domain.api.sharing.StopSharingUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareLinkControllerTest {

    private val share = Share(
        shareId = "abcdefghijklmnop",
        kind = SharedLinkKind.SONG,
        fileName = "song.cho",
        title = "Song",
        link = requireNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "abcdefghijklmnop",
            parts = listOf("fileid", "rlkey"),
            title = "Song",
        )),
        sharedAt = null,
        state = ShareState.OK,
    )

    private val songA = ShareTarget(SharedLinkKind.SONG, "a.cho")

    private val songB = ShareTarget(SharedLinkKind.SONG, "b.cho")

    @Test
    fun `the lists mark songs and setlists shared as links under any case of their name - and none whose copy is gone`() = runTest {
        val listed = MutableStateFlow(
            listOf(
                share.copy(shareId = "a", fileName = "Song.cho"),
                share.copy(shareId = "b", fileName = "dead.cho", state = ShareState.COPY_MISSING),
                share.copy(shareId = "c", kind = SharedLinkKind.SETLIST, fileName = "gig.setlist.json", state = ShareState.TOO_LARGE),
            ),
        )
        val (controller, _) = controller(shares = listed)
        runCurrent()

        assertEquals(setOf(LibraryFiles.identityKey("song.cho")), controller.sharedSongKeys.value)
        assertEquals(setOf("gig.setlist.json"), controller.sharedSetlistKeys.value)
        listed.value = emptyList()
        runCurrent()
        assertEquals(emptySet(), controller.sharedSongKeys.value)
    }

    @Test
    fun `a share is listed as stopping until its stop is over and a second request meanwhile is ignored`() = runTest {
        val answer = CompletableDeferred<SharingFailure?>()
        val stops = Stops(stop = { answer.await() })
        val (controller, messages) = controller(stops)

        controller.stop(share)
        controller.stop(share)
        runCurrent()

        assertEquals(setOf(share.shareId), controller.stoppingShareIds.value)
        answer.complete(null)
        runCurrent()
        assertEquals(emptySet(), controller.stoppingShareIds.value)
        assertEquals(1, stops.stopCount)
        assertTrue(messages.messageQueue.value.isEmpty())
    }

    @Test
    fun `a stop that fails says why and gives the share back`() = runTest {
        val (controller, messages) = controller(Stops(stop = { SharingFailure.NETWORK }))

        controller.stop(share)
        runCurrent()

        assertEquals(emptySet(), controller.stoppingShareIds.value)
        assertEquals(listOf<Message>(Message.StopSharingFailed(SharingFailure.NETWORK, SyncProviderId.DROPBOX)), messages.messageQueue.value.map { it.value })
    }

    @Test
    fun `a share’s drawings are being changed until the change is over and a failed one says why`() = runTest {
        val answers = mutableListOf<CompletableDeferred<SharingFailure?>>()
        val asked = mutableListOf<Pair<String, Boolean>>()
        val (controller, messages) = controller(
            drawings = object : SetShareDrawingsUseCase {
                override suspend fun invoke(shareId: String, isIncluded: Boolean): SharingFailure? {
                    asked += shareId to isIncluded
                    return CompletableDeferred<SharingFailure?>().also { answers += it }.await()
                }
            },
        )

        controller.setDrawingsIncluded(share, isIncluded = true)
        controller.setDrawingsIncluded(share, isIncluded = false)
        controller.setDrawingsIncluded(share, isIncluded = false)
        runCurrent()
        assertEquals(listOf(share.shareId to false), asked)
        assertEquals(mapOf(share.shareId to false), controller.changingDrawings.value)

        answers.single().complete(SharingFailure.NETWORK)
        runCurrent()
        assertEquals(emptyMap(), controller.changingDrawings.value)
        assertEquals(listOf<Message>(Message.ShareDrawingsFailed(SharingFailure.NETWORK, SyncProviderId.DROPBOX)), messages.messageQueue.value.map { it.value })
    }

    @Test
    fun `stopping everything that fails says why and gives every share back`() = runTest {
        val (controller, messages) = controller(Stops(stopEverything = { SharingFailure.AUTHORIZATION }))
        runCurrent()

        controller.stopEverything()
        assertTrue(controller.isStoppingEverything.value)
        runCurrent()

        assertFalse(controller.isStoppingEverything.value)
        assertEquals(
            listOf<Message>(Message.StopSharingEverythingFailed(SharingFailure.AUTHORIZATION, SyncProviderId.DROPBOX)),
            messages.messageQueue.value.map { it.value },
        )
    }

    @Test
    fun `an item’s link is made while another’s is still being made - each ending in its own entry`() = runTest {
        val creations = Creations()
        val (controller, _) = controller(creations = creations)

        controller.create(songA, title = "A", includesDrawings = true)
        runCurrent()
        controller.create(songB, title = "B", includesDrawings = true)
        runCurrent()

        assertEquals(listOf("a.cho", "b.cho"), creations.fileNames)
        creations.answer("b.cho", CreateShareResult.TooLarge)
        creations.answer("a.cho", CreateShareResult.Missing)
        runCurrent()
        assertEquals(CreateShareResult.Missing, controller.creations.value[songA]?.result)
        assertEquals(CreateShareResult.TooLarge, controller.creations.value[songB]?.result)
    }

    @Test
    fun `a second create link for an item whose link is being made is ignored`() = runTest {
        val creations = Creations()
        val (controller, _) = controller(creations = creations)

        controller.create(songA, title = "A", includesDrawings = true)
        runCurrent()
        controller.create(songA, title = "A", includesDrawings = true)
        runCurrent()

        assertEquals(listOf("a.cho"), creations.fileNames)
    }

    @Test
    fun `drawings that could not be left out of a link another device had made are said to be in it`() = runTest {
        val listed = MutableStateFlow(emptyList<Share>())
        val creations = Creations()
        val (controller, messages) = controller(creations = creations, shares = listed)

        controller.create(songA, title = "A", includesDrawings = false)
        runCurrent()
        listed.value = listOf(share.copy(fileName = "a.cho"))
        runCurrent()
        creations.answer("a.cho", CreateShareResult.Failed(SharingFailure.NETWORK))
        runCurrent()

        assertEquals(listOf<Message>(Message.ShareDrawingsFailed(SharingFailure.NETWORK, SyncProviderId.DROPBOX)), messages.messageQueue.value.map { it.value })
        assertNull(controller.creations.value[songA])
    }

    @Test
    fun `a link that could not be made without drawings leaves saying so to its screen`() = runTest {
        val creations = Creations()
        val (controller, messages) = controller(creations = creations, shares = flowOf(emptyList()))

        controller.create(songA, title = "A", includesDrawings = false)
        runCurrent()
        creations.answer("a.cho", CreateShareResult.Failed(SharingFailure.NETWORK))
        runCurrent()

        assertEquals(CreateShareResult.Failed(SharingFailure.NETWORK), controller.creations.value[songA]?.result)
        assertTrue(messages.messageQueue.value.isEmpty())
    }

    @Test
    fun `forgetting a creation keeps one still running and drops one that is over`() = runTest {
        val creations = Creations()
        val (controller, _) = controller(creations = creations)

        controller.create(songA, title = "A", includesDrawings = true)
        runCurrent()
        controller.forgetCreation(songA)
        assertEquals(ShareCreation(songA, result = null), controller.creations.value[songA])

        creations.answer("a.cho", CreateShareResult.TooLarge)
        runCurrent()
        controller.forgetCreation(songA)
        assertNull(controller.creations.value[songA])
    }

    @Test
    fun `a share made here goes once the account’s list has named it and then let it go`() = runTest {
        val listed = MutableStateFlow(emptyList<Share>())
        val creations = Creations()
        val (controller, _) = controller(creations = creations, shares = listed)
        val made = share.copy(fileName = "a.cho")

        controller.create(songA, title = "A", includesDrawings = true)
        runCurrent()
        creations.answer("a.cho", CreateShareResult.Shared(made))
        runCurrent()
        assertEquals(CreateShareResult.Shared(made), controller.creations.value[songA]?.result)

        listed.value = listOf(made)
        runCurrent()
        listed.value = emptyList()
        runCurrent()

        assertNull(controller.creations.value[songA])
    }

    @Test
    fun `whether stops are pending follows the use case`() = runTest {
        val pendingStops = MutableStateFlow(false)
        val (controller) = controller(pendingStops = pendingStops)
        runCurrent()
        assertFalse(controller.hasPendingStops.value)

        pendingStops.value = true
        runCurrent()

        assertTrue(controller.hasPendingStops.value)
    }

    @Test
    fun `what follows stopping everything happens only once every share is stopped`() = runTest {
        var followed = 0
        val (failing, _) = controller(Stops(stopEverything = { SharingFailure.NETWORK }))
        failing.stopEverything { followed++ }
        runCurrent()
        assertEquals(0, followed)

        val (working, _) = controller(Stops(stopEverything = { null }))
        working.stopEverything { followed++ }
        runCurrent()
        assertEquals(1, followed)
    }

    @Test
    fun `what follows a stop of everything asked for while one runs happens once the running one succeeds`() = runTest {
        val answer = CompletableDeferred<SharingFailure?>()
        var calls = 0
        val (controller, _) = controller(Stops(stopEverything = { calls++; answer.await() }))
        val followed = mutableListOf<String>()

        controller.stopEverything { followed += "first" }
        runCurrent()
        controller.stopEverything { followed += "second" }
        runCurrent()
        assertEquals(emptyList(), followed)

        answer.complete(null)
        runCurrent()
        assertEquals(listOf("first", "second"), followed)
        assertEquals(1, calls)
        assertFalse(controller.isStoppingEverything.value)
    }

    @Test
    fun `what follows a stop of everything asked for while one runs is dropped where the running one fails`() = runTest {
        val answer = CompletableDeferred<SharingFailure?>()
        val (controller, _) = controller(Stops(stopEverything = { answer.await() }))
        var followed = 0

        controller.stopEverything { followed++ }
        runCurrent()
        controller.stopEverything { followed++ }
        answer.complete(SharingFailure.NETWORK)
        runCurrent()

        assertEquals(0, followed)
    }

    @Test
    fun `why the list could not be read is known until it can be or the account is disconnected`() = runTest {
        val syncState = MutableStateFlow<SyncState>(CONNECTED)
        var answer: SharingFailure? = SharingFailure.AUTHORIZATION
        val (controller, _) = controller(
            loading = object : LoadSharedLinksUseCase {
                override suspend operator fun invoke() = answer
            },
            syncState = syncState,
        )
        runCurrent()
        controller.refresh()
        assertEquals(SharingFailure.AUTHORIZATION, controller.refreshFailure.value)

        syncState.value = SyncState.Disconnected
        runCurrent()
        assertNull(controller.refreshFailure.value)

        syncState.value = CONNECTED
        runCurrent()
        answer = SharingFailure.NETWORK
        controller.refresh()
        assertEquals(SharingFailure.NETWORK, controller.refreshFailure.value)
        answer = null
        controller.refresh()
        assertNull(controller.refreshFailure.value)
    }

    private fun TestScope.controller(
        stops: Stops = Stops(),
        creations: CreateShareLinkUseCase = Unused,
        drawings: SetShareDrawingsUseCase = Unused,
        pendingStops: Flow<Boolean> = flowOf(false),
        shares: Flow<List<Share>> = flowOf(listOf(share)),
        loading: LoadSharedLinksUseCase = Unused,
        syncState: Flow<SyncState> = flowOf(SyncState.Disconnected),
    ): Pair<ShareLinkController, MessageSink> {
        val messages = MessageSink(backgroundScope)
        val controller = ShareLinkController(
            scope = backgroundScope,
            messageSink = messages,
            useCases = ShareLinkUseCases(
                getSharedLinks = object : GetSharedLinksUseCase {
                    override fun invoke() = shares
                },
                getPendingShareStops = object : GetPendingShareStopsUseCase {
                    override fun invoke() = pendingStops
                },
                createShareLink = creations,
                setShareDrawings = drawings,
                stopSharing = stops,
                stopSharingEverything = stops,
                loadSharedLinks = loading,
            ),
            syncState = syncState,
        )
        return controller to messages
    }

    /** Makes each link only once the test answers for its file. */
    private class Creations : CreateShareLinkUseCase {

        private val answers = mutableMapOf<String, CompletableDeferred<CreateShareResult>>()

        val fileNames = mutableListOf<String>()

        fun answer(fileName: String, result: CreateShareResult) = answers.getValue(fileName).complete(result)

        override suspend operator fun invoke(kind: SharedLinkKind, fileName: String, title: String, includesDrawings: Boolean): CreateShareResult {
            fileNames += fileName
            return answers.getOrPut(fileName) { CompletableDeferred() }.await()
        }
    }

    private class Stops(
        private val stop: suspend () -> SharingFailure? = { error("Not expected.") },
        private val stopEverything: suspend () -> SharingFailure? = { error("Not expected.") },
    ) : StopSharingUseCase, StopSharingEverythingUseCase {

        var stopCount = 0

        override suspend operator fun invoke(shareId: String): SharingFailure? {
            stopCount++
            return stop()
        }

        override suspend operator fun invoke() = stopEverything()
    }

    private object Unused : CreateShareLinkUseCase, SetShareDrawingsUseCase, LoadSharedLinksUseCase {
        override suspend operator fun invoke(kind: SharedLinkKind, fileName: String, title: String, includesDrawings: Boolean): CreateShareResult = error("Not expected.")
        override suspend operator fun invoke(shareId: String, isIncluded: Boolean): SharingFailure? = error("Not expected.")
        override suspend operator fun invoke(): SharingFailure? = error("Not expected.")
    }

    private companion object {
        val CONNECTED = SyncState.Connected(
            account = SyncAccount(providerId = SyncProviderId.DROPBOX, id = "id", displayName = "Name", email = null),
            progress = null,
            lastSyncedAt = null,
            lastOutcome = null,
        )
    }
}
