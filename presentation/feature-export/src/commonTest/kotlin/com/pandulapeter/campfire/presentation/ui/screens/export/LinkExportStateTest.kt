/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.library.LibrarySyncSteps
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.ui.share.ShareCreation
import com.pandulapeter.campfire.presentation.ui.share.ShareTarget
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.share_not_connected_any
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkExportStateTest {

    private val target = ShareTarget(SharedLinkKind.SETLIST, "set.setlist.json")

    private val connected = SyncState.Connected(
        account = SyncAccount(SyncProviderId.DROPBOX, id = "id", displayName = "Name", email = null),
        progress = null,
        lastSyncedAt = null,
        lastOutcome = null,
    )

    @Test
    fun `without a connection the screen offers to connect - whatever is shared`() {
        val shares = listOf(share())
        assertEquals(LinkExportState.NotConnected(listOf(SyncProviderId.DROPBOX)), stateOf(SyncState.Disconnected, shares))
        assertEquals(LinkExportState.Connecting, stateOf(SyncState.Connecting(SyncProviderId.DROPBOX), shares))
        assertEquals(
            LinkExportState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.NETWORK),
            stateOf(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.NETWORK, isStored = true), shares),
        )
        assertEquals(LinkAction.CONNECT, linkActionOf(LinkExportState.NotConnected(listOf(SyncProviderId.DROPBOX))))
        assertEquals(LinkAction.CANCEL, linkActionOf(LinkExportState.Connecting))
        assertEquals(
            LinkAction.CONNECT_AGAIN,
            linkActionOf(LinkExportState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.NETWORK)),
        )
    }

    @Test
    fun `a first connection that failed with nothing stored offers every service with its reason`() {
        val both = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)
        val state = stateOf(SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.NETWORK, isStored = false), syncProviders = both)
        assertEquals(
            LinkExportState.NotConnected(both, failure = LinkExportState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.NETWORK)),
            state,
        )
        assertNull(linkActionOf(state))
    }

    @Test
    fun `a build offering two services leaves the floating button out and names both`() {
        val both = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)
        val state = stateOf(SyncState.Disconnected, syncProviders = both)
        assertEquals(LinkExportState.NotConnected(both), state)
        assertNull(linkActionOf(state))
        assertEquals(Res.string.share_not_connected_any, notConnectedMessageOf(both))
    }

    @Test
    fun `an item the account lists is shared - whichever device shared it`() {
        val share = share()
        assertEquals(LinkExportState.Shared(share), stateOf(connected, listOf(share(fileName = "other.setlist.json"), share)))
        assertEquals(LinkAction.COPY, linkActionOf(LinkExportState.Shared(share)))
    }

    @Test
    fun `an item another device shared is not passed on while its link is still being made as asked here`() {
        assertEquals(LinkExportState.Creating, stateOf(connected, listOf(share()), creation = ShareCreation(target, result = null)))
    }

    @Test
    fun `a song and a setlist of one file name are different items`() {
        assertEquals(LinkExportState.NotShared, stateOf(connected, listOf(share(kind = SharedLinkKind.SONG))))
        assertEquals(LinkAction.CREATE, linkActionOf(LinkExportState.NotShared))
    }

    @Test
    fun `a link is up to date once a run ended that moved every file it carries`() {
        assertEquals(LinkStatus.UP_TO_DATE, statusAfter(SyncOutcome.Success(SyncSummary(uploaded = 3))))
        assertEquals(LinkStatus.UP_TO_DATE, statusAfter(SyncOutcome.Success(SyncSummary(failed = listOf("elsewhere.cho"), failedSteps = setOf(LibrarySyncSteps.PREFERENCES)))))
    }

    @Test
    fun `a link whose copy or one of whose files did not move needs attention`() {
        assertEquals(LinkStatus.NEEDS_ATTENTION, statusAfter(SyncOutcome.Success(SyncSummary(failedSteps = setOf(LibrarySyncSteps.SHARED_COPIES)))))
        assertEquals(LinkStatus.NEEDS_ATTENTION, statusAfter(SyncOutcome.Success(SyncSummary(failed = listOf("set.setlist.json")))))
        assertEquals(LinkStatus.NEEDS_ATTENTION, statusAfter(SyncOutcome.Success(SyncSummary(failed = listOf("Song.cho")))))
    }

    @Test
    fun `a link waits for a connection where only that is missing and needs attention where sync stopped for anything else`() {
        SyncFailureReason.entries.forEach { reason ->
            val expected = if (reason == SyncFailureReason.NETWORK) LinkStatus.WAITING_FOR_CONNECTION else LinkStatus.NEEDS_ATTENTION
            assertEquals(expected, statusAfter(SyncOutcome.Failure(reason)))
        }
        assertEquals(LinkStatus.NEEDS_ATTENTION, statusAfter(SyncOutcome.Interrupted))
        assertEquals(LinkStatus.NEEDS_ATTENTION, statusAfter(SyncOutcome.DeletionsNeedConfirmation(count = 9, total = 10, direction = SyncDeletionDirection.LOCAL)))
    }

    @Test
    fun `a link is updating while a run goes on and until the first one ended`() {
        assertEquals(LinkStatus.UPDATING, statusAfter(null))
        assertEquals(LinkStatus.UPDATING, statusAfter(SyncOutcome.Failure(SyncFailureReason.NETWORK), progress = SyncProgress()))
    }

    @Test
    fun `an item gone from the library or grown too large says so whatever sync does`() {
        assertEquals(LinkStatus.ORPHANED, statusAfter(SyncOutcome.Interrupted, state = ShareState.ORPHANED))
        assertEquals(LinkStatus.TOO_LARGE, statusAfter(null, progress = SyncProgress(), state = ShareState.TOO_LARGE))
    }

    private fun statusAfter(outcome: SyncOutcome?, progress: SyncProgress? = null, state: ShareState = ShareState.OK) =
        linkStatusOf(share(state = state), connected.copy(progress = progress, lastOutcome = outcome), fileNames = listOf("set.setlist.json", "song.cho"))

    @Test
    fun `a share whose copy is gone says so and is replaced by a new one`() {
        val dead = share(state = ShareState.COPY_MISSING)
        assertEquals(LinkExportState.CopyMissing, stateOf(connected, listOf(dead)))
        assertEquals(LinkAction.CREATE, linkActionOf(LinkExportState.CopyMissing))
        assertEquals(LinkExportState.Creating, stateOf(connected, listOf(dead), creation = ShareCreation(target, result = null)))
        val replacement = share().copy(shareId = "replacement")
        assertEquals(
            LinkExportState.Shared(replacement),
            stateOf(connected, listOf(dead), creation = ShareCreation(target, CreateShareResult.Shared(replacement))),
        )
    }

    @Test
    fun `a share being made or stopped is work in progress with nothing to press`() {
        assertEquals(LinkExportState.Creating, stateOf(connected, creation = ShareCreation(target, result = null)))
        val share = share()
        assertEquals(LinkExportState.Stopping, stateOf(connected, listOf(share), stoppingShareIds = setOf(share.shareId)))
        assertEquals(LinkExportState.Stopping, stateOf(connected, creation = ShareCreation(target, CreateShareResult.Shared(share)), stoppingShareIds = setOf(share.shareId)))
        assertNull(linkActionOf(LinkExportState.Creating))
        assertNull(linkActionOf(LinkExportState.Stopping))
    }

    @Test
    fun `a share just made is shown before the account’s list catches up`() {
        val share = share()
        assertEquals(LinkExportState.Shared(share), stateOf(connected, creation = ShareCreation(target, CreateShareResult.Shared(share))))
    }

    @Test
    fun `how sharing another item went is not this one’s`() {
        val other = ShareTarget(SharedLinkKind.SONG, "a.cho")
        assertEquals(LinkExportState.NotShared, stateOf(connected, creation = ShareCreation(other, CreateShareResult.TooLarge)))
        assertEquals(LinkExportState.NotShared, stateOf(connected, creation = ShareCreation(other, result = null)))
    }

    @Test
    fun `another item’s share being made leaves this one’s create link to press`() {
        val state = stateOf(connected, creation = ShareCreation(ShareTarget(SharedLinkKind.SONG, "a.cho"), result = null))
        assertEquals(LinkExportState.NotShared, state)
        assertEquals(LinkAction.CREATE, linkActionOf(state))
    }

    @Test
    fun `a failure is told apart by what can be done about it`() {
        fun actionAfter(result: CreateShareResult) = linkActionOf(stateOf(connected, creation = ShareCreation(target, result)))
        assertEquals(LinkAction.CONNECT_AGAIN, actionAfter(CreateShareResult.Failed(SharingFailure.SCOPE_MISSING)))
        assertEquals(LinkAction.CONNECT_AGAIN, actionAfter(CreateShareResult.Failed(SharingFailure.AUTHORIZATION)))
        assertEquals(LinkAction.TRY_AGAIN, actionAfter(CreateShareResult.Failed(SharingFailure.NETWORK)))
        assertEquals(LinkAction.TRY_AGAIN, actionAfter(CreateShareResult.Failed(SharingFailure.REFUSED)))
        assertNull(actionAfter(CreateShareResult.TooLarge))
        assertNull(actionAfter(CreateShareResult.Missing))
        assertNull(actionAfter(CreateShareResult.Failed(SharingFailure.NOT_PUBLIC)))
        assertNull(actionAfter(CreateShareResult.Failed(SharingFailure.REMOTE_STORAGE_FULL)))
        assertNull(actionAfter(CreateShareResult.Failed(SharingFailure.NEWER_VERSION)))
        assertEquals(
            LinkExportState.Failed(LinkProblem.SCOPE_MISSING),
            stateOf(connected, creation = ShareCreation(target, CreateShareResult.Failed(SharingFailure.SCOPE_MISSING))),
        )
    }

    private fun stateOf(
        syncState: SyncState,
        shares: List<Share> = emptyList(),
        creation: ShareCreation? = null,
        stoppingShareIds: Set<String> = emptySet(),
        syncProviders: List<SyncProviderId> = listOf(SyncProviderId.DROPBOX),
    ) = linkExportStateOf(
        syncState = syncState,
        syncProviders = syncProviders,
        target = target,
        shares = shares,
        creation = creation,
        stoppingShareIds = stoppingShareIds,
    )

    private fun share(
        kind: SharedLinkKind = target.kind,
        fileName: String = target.fileName,
        state: ShareState = ShareState.OK,
    ) = Share(
        shareId = "${kind.id}:$fileName",
        kind = kind,
        fileName = fileName,
        title = "Set",
        link = requireNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = kind,
            shareId = "abcdefghijklmnop",
            parts = listOf("fileid", "rlkey"),
            title = "Set",
        )),
        sharedAt = null,
        state = state,
    )
}
