/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.sync.implementation.FakePendingAuthorizationStore
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncAuthenticator
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.TEST_ACCOUNT
import com.pandulapeter.campfire.data.sync.implementation.TEST_COMPLETION_PAGE
import com.pandulapeter.campfire.data.sync.implementation.TEST_REDIRECT
import com.pandulapeter.campfire.data.sync.implementation.syncRepository
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.source.remote.api.sync.PendingAuthorization
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Forgetting the connection a previous installation left in a store that outlives the app, without a word to the
 * service, and the note that keeps every start up trying again until it has (see [SyncConnectionManager]).
 */
class SyncConnectionManagerForgettingTest {

    @Test
    fun `forgetting the connection leaves nothing to restore`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)

        repository.forgetStoredConnection()
        val result = repository.restore {}

        assertEquals(
            SyncRepository.RestoreResult(isConnected = false, wasInterrupted = false),
            result,
        )
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertNull(stateLocalSource.index)
    }

    @Test
    fun `forgetting the connection tells the service nothing`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onDisconnect = { fail("The service was told.") } }
        val repository = syncRepository(provider = provider)

        repository.forgetStoredConnection()

        assertTrue(provider.hasForgottenCredentials)
        assertFalse(provider.connected)
    }

    @Test
    fun `forgetting the connection drops an unfinished authorization`() = runTest {
        val store = FakePendingAuthorizationStore().apply {
            pending = PendingAuthorization(SyncProviderId.DROPBOX, state = "state", verifier = "verifier", redirectUri = null, isReconnect = false)
        }
        val repository = syncRepository(provider = FakeSyncProvider(), pendingAuthorizationStore = store)

        repository.forgetStoredConnection()

        assertNull(store.loadPendingAuthorization())
    }

    @Test
    fun `forgetting the connection keeps an authorization the start up brings the answer to`() = runTest {
        val store = FakePendingAuthorizationStore().apply {
            pending = PendingAuthorization(SyncProviderId.DROPBOX, state = "state", verifier = "verifier", redirectUri = null, isReconnect = false)
        }
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = {
                connected = true
                TEST_ACCOUNT
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
            pendingAuthorizationStore = store,
        )

        var returned = false
        repository.forgetStoredConnection()
        val result = repository.restore { returned = true }

        assertTrue(returned)
        assertTrue(result.isConnected)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `an ordinary launch does not forget anything`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource().apply { onSetForgettingOwed = { fail("A forgetting was noted.") } }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)

        val result = repository.restore {}

        assertTrue(result.isConnected)
        assertFalse(provider.hasForgottenCredentials)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `a forgetting that fails restores nothing and is owed`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onForgetStoredCredentials = { error("The Keychain is locked.") } }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)

        repository.forgetStoredConnection()
        val result = repository.restore {}

        assertFalse(result.isConnected)
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertTrue(stateLocalSource.isForgettingOwed)
        assertTrue(provider.connected)
    }

    @Test
    fun `the next start up forgets what the first one could not`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onForgetStoredCredentials = { error("The Keychain is locked.") } }
        syncRepository(provider = provider, stateLocalSource = stateLocalSource).forgetStoredConnection()
        provider.onForgetStoredCredentials = {}

        assertFalse(syncRepository(provider = provider, stateLocalSource = stateLocalSource).restore {}.isConnected)
        assertTrue(provider.hasForgottenCredentials)
        assertFalse(stateLocalSource.isForgettingOwed)

        provider.connected = true
        assertTrue(syncRepository(provider = provider, stateLocalSource = stateLocalSource).restore {}.isConnected)
    }

    @Test
    fun `a forgetting that works leaves nothing owed`() = runTest {
        val notes = mutableListOf<Boolean>()
        val stateLocalSource = FakeSyncIndexLocalSource().apply { onSetForgettingOwed = { notes += it } }
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        repository.forgetStoredConnection()

        assertEquals(listOf(true, false), notes)
        assertFalse(stateLocalSource.isForgettingOwed)
    }

    @Test
    fun `connecting crosses off a forgetting still owed`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource().apply { isForgettingOwed = true }
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply {
            connected = false
            onCompleteAuthorization = {
                connected = true
                TEST_ACCOUNT
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(
                outcome = SyncAuthenticator.AuthorizationOutcome.Received("https://example.com/?code=c&state=state"),
            ),
            stateLocalSource = stateLocalSource,
        )

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
        assertFalse(stateLocalSource.isForgettingOwed)
        assertTrue(syncRepository(provider = provider, stateLocalSource = stateLocalSource).restore {}.isConnected)
    }

    @Test
    fun `not knowing whether forgetting is owed restores as usual`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource().apply { onIsForgettingOwed = { error("Not readable.") } }
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        assertTrue(repository.restore {}.isConnected)
    }

    @Test
    fun `forgetting the connection has every provider forget its own`() = runTest {
        val dropbox = FakeSyncProvider(account = TEST_ACCOUNT)
        val other = FakeSyncProvider(id = OTHER)
        val repository = syncRepository(provider = dropbox, otherProvider = other)

        repository.forgetStoredConnection()

        assertTrue(dropbox.hasForgottenCredentials)
        assertTrue(other.hasForgottenCredentials)
        assertFalse(repository.restore {}.isConnected)
    }

    @Test
    fun `an answer for a provider the build does not have keeps nothing from being forgotten`() = runTest {
        val store = FakePendingAuthorizationStore().apply {
            pending = PendingAuthorization(OTHER, state = "state", verifier = "verifier", redirectUri = null, isReconnect = false)
        }
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
            pendingAuthorizationStore = store,
        )

        repository.forgetStoredConnection()

        assertTrue(provider.hasForgottenCredentials)
        assertNull(store.pending)
        assertFalse(repository.restore {}.isConnected)
    }

    private companion object {
        val OTHER = SyncProviderId("test-other")
    }
}
