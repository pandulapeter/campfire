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

import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message_any
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message_google_drive
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncProviderChoiceTest {

    private val both = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)

    @Test
    fun `without a connection every offered service is connectable in the build’s order`() =
        assertEquals(both, SyncState.Disconnected.providersToConnect(both))

    @Test
    fun `a failed connection is connected again only through its own service`() = assertEquals(
        listOf(SyncProviderId.GOOGLE_DRIVE),
        SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.AUTHORIZATION).providersToConnect(both),
    )

    @Test
    fun `nothing is connectable while connecting or connected`() {
        assertEquals(emptyList(), SyncState.Connecting(SyncProviderId.DROPBOX).providersToConnect(both))
        val account = SyncAccount(SyncProviderId.DROPBOX, id = "id", displayName = "Name", email = null)
        assertEquals(emptyList(), SyncState.Connected(account, progress = null, lastSyncedAt = null, lastOutcome = null).providersToConnect(both))
    }

    @Test
    fun `a build offering no service connects nothing`() = assertEquals(emptyList(), SyncState.Disconnected.providersToConnect(emptyList()))

    @Test
    fun `a sentence before the choice names both services where the build offers both and else the one it has`() {
        fun offered(providers: List<SyncProviderId>) = offeredProvidersString(
            providers = providers,
            dropbox = Res.string.onboarding_sync_message,
            googleDrive = Res.string.onboarding_sync_message_google_drive,
            any = Res.string.onboarding_sync_message_any,
        )
        assertEquals(Res.string.onboarding_sync_message_any, offered(both))
        assertEquals(Res.string.onboarding_sync_message, offered(listOf(SyncProviderId.DROPBOX)))
        assertEquals(Res.string.onboarding_sync_message_google_drive, offered(listOf(SyncProviderId.GOOGLE_DRIVE)))
    }

    @Test
    fun `a Connect is described for both services where the build offers both and else only for Drive`() {
        assertEquals(true, SyncProviderId.DROPBOX.isFolderDescribed(both))
        assertEquals(true, SyncProviderId.GOOGLE_DRIVE.isFolderDescribed(both))
        assertEquals(false, SyncProviderId.DROPBOX.isFolderDescribed(listOf(SyncProviderId.DROPBOX)))
        assertEquals(true, SyncProviderId.GOOGLE_DRIVE.isFolderDescribed(listOf(SyncProviderId.GOOGLE_DRIVE)))
    }
}
