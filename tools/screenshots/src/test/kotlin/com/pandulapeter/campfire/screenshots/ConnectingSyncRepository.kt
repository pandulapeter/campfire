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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Sync in a build offering [availableProviders], connected to Dropbox or not as [isConnected] says, or in [initialState]
 * where a test gives one, whose disconnect leaves it disconnected and whose connect
 * waits for a consent page that answers once [consent] is completed, or until it is cancelled. It records the disconnect and the cancels, and
 * runs nothing.
 */
internal class ConnectingSyncRepository(
    private val isConnected: Boolean,
    override val availableProviders: List<SyncProviderId> = listOf(SyncProviderId.DROPBOX),
    initialState: SyncState? = null,
) : SyncRepository {

    override val syncState = MutableStateFlow(
        initialState ?: if (isConnected) connectedTo(SyncProviderId.DROPBOX) else SyncState.Disconnected,
    )

    /** The user's yes on the consent page. */
    val consent = CompletableDeferred<Unit>()

    /** Null until a disconnect, then whether it was one to move. */
    @Volatile
    var disconnectedAsMove: Boolean? = null

    @Volatile
    var cancelCount = 0

    override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit) =
        SyncRepository.RestoreResult(isConnected = isConnected, wasInterrupted = false)

    /** The services connecting was asked of, in order. */
    val connectedProviders = mutableListOf<SyncProviderId>()

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage): Boolean {
        connectedProviders += providerId
        syncState.value = SyncState.Connecting(providerId)
        consent.await()
        syncState.value = connectedTo(providerId)
        return true
    }

    private fun connectedTo(providerId: SyncProviderId) = SyncState.Connected(
        account = SyncAccount(providerId = providerId, id = "test", displayName = "Someone", email = null),
        progress = null,
        lastSyncedAt = null,
        lastOutcome = null,
        libraryMovedNotice = null,
    )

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

    /** The answers runs were started with, in order: what the user chose about a run that stopped to ask. */
    val deletionPolicies = CopyOnWriteArrayList<SyncDeletionPolicy>()

    override fun synchronize(deletionPolicy: SyncDeletionPolicy): Boolean {
        deletionPolicies += deletionPolicy
        return false
    }

    override fun scheduleSynchronization() = Unit

    override fun synchronizeOnReturn() = Unit

    override suspend fun watchRemoteChanges() = Unit

    override fun startScheduledSynchronization(): SyncProgress? = null

    override fun cancelSynchronization() = Unit

    override fun cancelSynchronizationBySystem() = Unit
}
