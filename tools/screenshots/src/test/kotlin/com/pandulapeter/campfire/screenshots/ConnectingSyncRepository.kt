/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Sync with Dropbox, connected or not as [isConnected] says, whose disconnect leaves it disconnected and whose connect
 * waits for a consent page that never answers, until it is cancelled. It records the disconnect and the cancels, and
 * runs nothing.
 */
internal class ConnectingSyncRepository(private val isConnected: Boolean) : SyncRepository {

    override val syncState = MutableStateFlow<SyncState>(
        if (isConnected) {
            SyncState.Connected(
                account = SyncAccount(providerId = SyncProviderId.DROPBOX, id = "test", displayName = "Someone", email = null),
                progress = null,
                lastSyncedAt = null,
                lastOutcome = null,
                libraryMovedNotice = null,
            )
        } else {
            SyncState.Disconnected
        },
    )

    override val availableProviders = listOf(SyncProviderId.DROPBOX)

    /** Null until a disconnect, then whether it was one to move. */
    @Volatile
    var disconnectedAsMove: Boolean? = null

    @Volatile
    var cancelCount = 0

    override suspend fun restore(onReturnedFromAuthorization: () -> Unit) =
        SyncRepository.RestoreResult(isConnected = isConnected, wasInterrupted = false)

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage): Boolean {
        syncState.value = SyncState.Connecting(providerId)
        awaitCancellation()
    }

    override suspend fun cancelConnection() {
        cancelCount++
        syncState.value = SyncState.Disconnected
    }

    override suspend fun disconnect(isMoving: Boolean): Boolean {
        disconnectedAsMove = isMoving
        syncState.value = SyncState.Disconnected
        return true
    }

    override suspend fun dismissLibraryMovedNotice() = Unit

    override suspend fun forgetStoredConnection() = Unit

    override fun synchronize(deletionPolicy: SyncDeletionPolicy) = false

    override fun scheduleSynchronization() = Unit

    override fun synchronizeOnReturn() = Unit

    override suspend fun watchRemoteChanges() = Unit

    override fun startScheduledSynchronization(): SyncProgress? = null

    override fun cancelSynchronization() = Unit
}
