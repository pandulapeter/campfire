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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncControllerDisconnectTest {

    @Test
    fun `a disconnect is shown as running until it is over and a second one meanwhile is ignored`() = runTest {
        val disconnects = Disconnects()
        val controller = controller(disconnects)
        assertFalse(controller.isDisconnecting.value)

        controller.disconnectSyncProvider(isMoving = true)
        runCurrent()
        assertTrue(controller.isDisconnecting.value)
        controller.disconnectSyncProvider()
        runCurrent()

        disconnects.answer.complete(true)
        runCurrent()
        assertFalse(controller.isDisconnecting.value)
        assertEquals(listOf(true), disconnects.calls)
    }

    @Test
    fun `a disconnect that throws is no longer shown as running`() = runTest {
        val disconnects = Disconnects()
        val controller = controller(disconnects)

        controller.disconnectSyncProvider()
        runCurrent()
        disconnects.answer.completeExceptionally(IllegalStateException("Storage refused."))
        runCurrent()

        assertFalse(controller.isDisconnecting.value)
    }

    private fun TestScope.controller(disconnects: Disconnects) = SyncController(
        scope = backgroundScope,
        messageSink = MessageSink(backgroundScope),
        getSyncState = object : GetSyncStateUseCase {
            override fun invoke() = flowOf<SyncState>(SyncState.Disconnected)
        },
        getSyncProviders = object : GetSyncProvidersUseCase {
            override fun invoke() = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)
        },
        connectionUseCases = SyncConnectionUseCases(
            connectSyncProvider = Unused,
            disconnectSyncProvider = disconnects,
            cancelSyncConnection = Unused,
            forgetSyncConnection = Unused,
            restoreSync = Unused,
            dismissLibraryMovedNotice = Unused,
        ),
        synchronizeLibrary = Unused,
        synchronizeOnReturn = object : SynchronizeOnReturnUseCase {
            override fun invoke() = error("Not expected.")
        },
        watchRemoteChanges = Unused,
        cancelSynchronization = object : CancelSynchronizationUseCase {
            override fun invoke() = error("Not expected.")
        },
        userPreferences = flowOf(null),
    )

    /** Disconnects only once the test answers, recording whether each was a move. */
    private class Disconnects : DisconnectSyncProviderUseCase {

        val answer = CompletableDeferred<Boolean>()

        val calls = mutableListOf<Boolean>()

        override suspend fun invoke(isMoving: Boolean): Boolean {
            calls += isMoving
            return answer.await()
        }
    }

    private object Unused :
        ConnectSyncProviderUseCase,
        CancelSyncConnectionUseCase,
        ForgetSyncConnectionUseCase,
        RestoreSyncUseCase,
        DismissLibraryMovedNoticeUseCase,
        WatchRemoteChangesUseCase,
        SynchronizeLibraryUseCase {
        override suspend fun invoke(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage): Boolean = error("Not expected.")
        override suspend fun invoke(): Unit = error("Not expected.")
        override suspend fun invoke(onReturnedFromAuthorization: () -> Unit): Unit = error("Not expected.")
        override fun invoke(deletionPolicy: SyncDeletionPolicy): Unit = error("Not expected.")
    }
}
