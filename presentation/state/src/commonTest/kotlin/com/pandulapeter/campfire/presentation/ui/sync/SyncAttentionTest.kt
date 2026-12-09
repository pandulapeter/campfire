/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.data.model.sync.LibraryMovedNotice
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncAttentionTest {

    private val connected = SyncState.Connected(
        account = SyncAccount(SyncProviderId.DROPBOX, id = "id", displayName = "Name", email = null),
        progress = null,
        lastSyncedAt = null,
        lastOutcome = null,
    )

    @Test
    fun `a question about deletions waits for the user`() = assertTrue(
        connected.copy(lastOutcome = SyncOutcome.DeletionsNeedConfirmation(count = 3, total = 10, direction = SyncDeletionDirection.LOCAL))
            .isWaitingForUser,
    )

    @Test
    fun `another device’s move waits for the user`() =
        assertTrue(connected.copy(libraryMovedNotice = LibraryMovedNotice(id = "move", movedAt = 0L)).isWaitingForUser)

    @Test
    fun `a failed connection whose credentials are stored waits for the user`() = assertTrue(
        SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.AUTHORIZATION, isStored = true).isWaitingForUser,
    )

    @Test
    fun `a first connection that failed with nothing stored waits for nobody`() = assertFalse(
        SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.NETWORK, isStored = false).isWaitingForUser,
    )

    @Test
    fun `a connection that runs on its own or none at all waits for nobody`() {
        assertFalse(connected.isWaitingForUser)
        assertFalse(connected.copy(lastOutcome = SyncOutcome.Interrupted).isWaitingForUser)
        assertFalse(SyncState.Disconnected.isWaitingForUser)
        assertFalse(SyncState.Connecting(SyncProviderId.DROPBOX).isWaitingForUser)
    }
}
