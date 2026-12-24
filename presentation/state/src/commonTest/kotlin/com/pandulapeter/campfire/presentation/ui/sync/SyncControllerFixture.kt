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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.domain.api.sync.CancelSyncConnectionUseCase
import com.pandulapeter.campfire.domain.api.sync.CancelSynchronizationUseCase
import com.pandulapeter.campfire.domain.api.sync.ConnectSyncProviderUseCase
import com.pandulapeter.campfire.domain.api.sync.DisconnectSyncProviderUseCase
import com.pandulapeter.campfire.domain.api.sync.DismissLibraryMovedNoticeUseCase
import com.pandulapeter.campfire.domain.api.sync.ForgetSyncConnectionUseCase
import com.pandulapeter.campfire.domain.api.sync.GetSyncProvidersUseCase
import com.pandulapeter.campfire.domain.api.sync.GetSyncStateUseCase
import com.pandulapeter.campfire.domain.api.sync.RestoreSyncUseCase
import com.pandulapeter.campfire.domain.api.sync.SynchronizeLibraryUseCase
import com.pandulapeter.campfire.domain.api.sync.SynchronizeOnReturnUseCase
import com.pandulapeter.campfire.domain.api.sync.WatchRemoteChangesUseCase
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope

/** A [SyncController] over [syncState] that fails on every use case the test does not hand over. */
internal fun TestScope.syncController(
    syncState: Flow<SyncState> = flowOf(SyncState.Disconnected),
    connectSyncProvider: ConnectSyncProviderUseCase = UnusedSyncUseCases,
    disconnectSyncProvider: DisconnectSyncProviderUseCase = UnusedSyncUseCases,
    restoreSync: RestoreSyncUseCase = UnusedSyncUseCases,
    userPreferences: Flow<UserPreferences?> = flowOf(null),
    messageSink: MessageSink = MessageSink(backgroundScope),
    offerPreferenceSync: () -> Unit = { error("Not expected.") },
) = SyncController(
    scope = backgroundScope,
    messageSink = messageSink,
    getSyncState = object : GetSyncStateUseCase {
        override fun invoke() = syncState
    },
    getSyncProviders = object : GetSyncProvidersUseCase {
        override fun invoke() = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)
    },
    connectionUseCases = SyncConnectionUseCases(
        connectSyncProvider = connectSyncProvider,
        disconnectSyncProvider = disconnectSyncProvider,
        cancelSyncConnection = UnusedSyncUseCases,
        forgetSyncConnection = UnusedSyncUseCases,
        restoreSync = restoreSync,
        dismissLibraryMovedNotice = UnusedSyncUseCases,
    ),
    synchronizeLibrary = UnusedSyncUseCases,
    synchronizeOnReturn = object : SynchronizeOnReturnUseCase {
        override fun invoke() = error("Not expected.")
    },
    watchRemoteChanges = UnusedSyncUseCases,
    cancelSynchronization = object : CancelSynchronizationUseCase {
        override fun invoke() = error("Not expected.")
    },
    userPreferences = userPreferences,
    offerPreferenceSync = offerPreferenceSync,
)

private object UnusedSyncUseCases :
    ConnectSyncProviderUseCase,
    DisconnectSyncProviderUseCase,
    CancelSyncConnectionUseCase,
    ForgetSyncConnectionUseCase,
    RestoreSyncUseCase,
    DismissLibraryMovedNoticeUseCase,
    WatchRemoteChangesUseCase,
    SynchronizeLibraryUseCase {
    override suspend fun invoke(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage): Boolean = error("Not expected.")
    override suspend fun invoke(isMoving: Boolean): Boolean = error("Not expected.")
    override suspend fun invoke(): Unit = error("Not expected.")
    override suspend fun invoke(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit): Boolean = error("Not expected.")
    override fun invoke(deletionPolicy: SyncDeletionPolicy): Unit = error("Not expected.")
}
