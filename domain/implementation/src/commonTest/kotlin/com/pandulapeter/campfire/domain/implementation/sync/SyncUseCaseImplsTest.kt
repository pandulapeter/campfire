/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sync

import com.pandulapeter.campfire.domain.implementation.SyncRepositoryStub
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When connecting and starting up begin a sync run of their own, which is the only thing these use cases decide. */
class SyncUseCaseImplsTest {

    private val sync = FakeSyncRepository()
    private val synchronizeLibrary = SynchronizeLibraryUseCaseImpl(sync)

    @Test
    fun `a start up that finds the account connected starts a run that asks before deletions`() = runTest {
        sync.restored = SyncRepository.RestoreResult(isConnected = true, wasInterrupted = false)

        RestoreSyncUseCaseImpl(sync, synchronizeLibrary).invoke {}
        assertEquals(listOf(SyncDeletionPolicy.ASK), sync.policies)
    }

    @Test
    fun `a start up after the user stopped a run leaves it stopped`() = runTest {
        sync.restored = SyncRepository.RestoreResult(isConnected = true, wasInterrupted = true)

        RestoreSyncUseCaseImpl(sync, synchronizeLibrary).invoke {}
        assertEquals(0, sync.policies.size)
    }

    @Test
    fun `a start up that finds no account starts no run`() = runTest {
        sync.restored = SyncRepository.RestoreResult(isConnected = false, wasInterrupted = false)

        RestoreSyncUseCaseImpl(sync, synchronizeLibrary).invoke {}
        assertEquals(0, sync.policies.size)
    }

    @Test
    fun `a start up passes the return from a consent page on to its caller`() = runTest {
        sync.isReturningFromAuthorization = true
        var returned = false

        RestoreSyncUseCaseImpl(sync, synchronizeLibrary).invoke { returned = true }

        assertTrue(returned)
    }

    @Test
    fun `connecting starts a run and a failed connection does not`() = runTest {
        val connect = ConnectSyncProviderUseCaseImpl(sync, synchronizeLibrary)

        sync.isConnecting = false
        assertFalse(connect(SyncProviderId.DROPBOX, COMPLETION_PAGE))
        assertEquals(0, sync.policies.size)

        sync.isConnecting = true
        assertTrue(connect(SyncProviderId.DROPBOX, COMPLETION_PAGE))
        assertEquals(1, sync.policies.size)
    }

    private class FakeSyncRepository : SyncRepositoryStub() {
        var restored = SyncRepository.RestoreResult(isConnected = false, wasInterrupted = false)
        var isReturningFromAuthorization = false
        var isConnecting = true
        val policies = mutableListOf<SyncDeletionPolicy>()

        override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit): SyncRepository.RestoreResult {
            if (isReturningFromAuthorization) onReturnedFromAuthorization(false)
            return restored
        }

        override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = isConnecting

        override fun synchronize(deletionPolicy: SyncDeletionPolicy): Boolean {
            policies += deletionPolicy
            return true
        }
    }

    private companion object {
        val COMPLETION_PAGE = AuthorizationCompletionPage(title = "Connected", message = "You can return to Campfire.")
    }
}
