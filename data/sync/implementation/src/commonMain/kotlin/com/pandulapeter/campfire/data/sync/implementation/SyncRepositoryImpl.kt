/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.sync.implementation.connection.LibraryMove
import com.pandulapeter.campfire.data.sync.implementation.connection.SyncConnectionManager
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRemoteWatcher
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunScheduler
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import org.koin.core.annotation.Single

/**
 * The state machine around [SyncEngine], and the only thing above the data layer that knows a service is involved
 * at all: the screens see a [SyncState], and which provider produced it is a detail of the `sync` package. A facade:
 * the connection is [SyncConnectionManager]'s, when a run starts [SyncRunScheduler]'s, and the state they report into
 * [SyncStateHolder]'s.
 */
@Single
internal class SyncRepositoryImpl(
    syncProviders: SyncProviders,
    stateHolder: SyncStateHolder,
    private val connectionManager: SyncConnectionManager,
    private val libraryMove: LibraryMove,
    private val scheduler: SyncRunScheduler,
    private val remoteWatcher: SyncRemoteWatcher,
) : SyncRepository {

    override val syncState = stateHolder.state
    override val availableProviders = syncProviders.all.map { it.id }

    override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit) =
        connectionManager.restore(onReturnedFromAuthorization = onReturnedFromAuthorization).let {
            SyncRepository.RestoreResult(isConnected = it.isConnected, wasInterrupted = it.wasInterrupted)
        }

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) =
        connectionManager.connect(providerId, completionPage)

    override suspend fun cancelConnection() = connectionManager.cancelConnection()

    override suspend fun disconnect(isMoving: Boolean) = connectionManager.disconnect(isMoving)

    override suspend fun dismissLibraryMovedNotice() = libraryMove.dismissNotice()

    override suspend fun forgetStoredConnection() = connectionManager.forgetStoredConnection()

    override fun synchronize(deletionPolicy: SyncDeletionPolicy) = scheduler.synchronize(deletionPolicy)

    override fun scheduleSynchronization() = scheduler.schedule(reason = SyncRunScheduler.RunReason.LIBRARY_CHANGE)

    override fun synchronizeOnReturn() = scheduler.synchronizeOnReturn()

    override suspend fun watchRemoteChanges() = remoteWatcher.watch()

    override fun startScheduledSynchronization() = scheduler.startScheduled()

    override fun cancelSynchronization() = scheduler.cancel()

    override fun cancelSynchronizationBySystem() = scheduler.cancelBySystem()
}
