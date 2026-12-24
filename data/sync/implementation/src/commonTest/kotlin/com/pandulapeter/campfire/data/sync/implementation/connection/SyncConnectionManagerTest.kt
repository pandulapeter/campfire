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
import com.pandulapeter.campfire.data.sync.implementation.RecordingLogger
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.TEST_ACCOUNT
import com.pandulapeter.campfire.data.sync.implementation.TEST_COMPLETION_PAGE
import com.pandulapeter.campfire.data.sync.implementation.TEST_REDIRECT
import com.pandulapeter.campfire.data.sync.implementation.awaitOutcome
import com.pandulapeter.campfire.data.sync.implementation.encoded
import com.pandulapeter.campfire.data.sync.implementation.index.indexKey
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncRepository
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.PendingAuthorization
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunScheduler.Companion.AUTOMATIC_RUN_DELAY
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.milliseconds

/**
 * Who is connected: restoring the connection at start up, connecting, cancelling, disconnecting and forgetting what a
 * previous installation left, driven through the repository, whose facade only hands these to [SyncConnectionManager],
 * over the same fakes a run uses.
 */
class SyncConnectionManagerTest {

    @Test
    fun `restoring again while a run is going leaves the run alone`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { gate.await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }
        val result = repository.restore {}

        assertTrue(result.isConnected)
        assertFalse(result.wasInterrupted)
        val state = assertIs<SyncState.Connected>(repository.syncState.value)
        assertTrue(state.isSyncing)
        assertNull(state.lastOutcome)
        assertTrue(assertNotNull(stateLocalSource.document).isRunInProgress)
        gate.complete(Unit)
        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
    }

    @Test
    fun `a run the user asked for and the process never came back from is taken up again rather than reported`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = """{"isRunInProgress":true}""")
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        assertFalse(repository.restore {}.wasInterrupted)
        assertFalse(repository.restore {}.wasInterrupted)
        assertNull((repository.syncState.value as SyncState.Connected).lastOutcome)
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
    }

    @Test
    fun `restoring again after the user stopped a run still reports it and starts nothing on return`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { CompletableDeferred<Unit>().await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }
        repository.cancelSynchronization()
        repository.syncState.first { (it as? SyncState.Connected)?.lastOutcome == SyncOutcome.Interrupted }

        assertTrue(repository.restore {}.wasInterrupted)
        repository.synchronizeOnReturn()
        val state = assertIs<SyncState.Connected>(repository.syncState.value)
        assertFalse(state.isSyncing)
        assertEquals(SyncOutcome.Interrupted, state.lastOutcome)
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
    }

    @Test
    fun `an interrupted automatic run is neither reported nor keeps the launch run from starting`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = """{"isRunInProgress":true,"isAutomaticRunInProgress":true}""")
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        assertFalse(repository.restore {}.wasInterrupted)
        assertNull((repository.syncState.value as SyncState.Connected).lastOutcome)
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
        assertFalse(assertNotNull(stateLocalSource.document).isAutomaticRunInProgress)
    }

    @Test
    fun `a disconnect that is cancelled after the credentials went still ends disconnected`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onDisconnect = { delay(1_000) } }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}

        val job = launch { repository.disconnect() }
        runCurrent()
        assertFalse(provider.connected)
        job.cancel()
        advanceUntilIdle()

        assertEquals(SyncState.Disconnected, repository.syncState.first { it == SyncState.Disconnected })
        assertNull(stateLocalSource.index)
    }

    @Test
    fun `a disconnect shows disconnected before the service has answered`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val revocationStarted = CompletableDeferred<Unit>()
        val provider = reconnectingProvider {
            revocationStarted.complete(Unit)
            awaitCancellation()
        }
        val repository = syncRepository(provider = provider, authenticator = RECONNECTING, stateLocalSource = stateLocalSource)
        repository.restore {}

        repository.disconnect()
        runCurrent()

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertNull(stateLocalSource.index)
        assertFalse(provider.connected)
        assertTrue(revocationStarted.isCompleted)
        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
        runCurrent()
        assertTrue(provider.connected)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `a second disconnect while the first is going does nothing more`() = runTest {
        var revocationsStarted = 0
        val provider = reconnectingProvider {
            revocationsStarted++
            awaitCancellation()
        }
        val repository = syncRepository(provider = provider)
        repository.restore {}

        repository.disconnect()
        repository.disconnect()
        runCurrent()

        assertEquals(1, revocationsStarted)
        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `connecting again cancels a revocation still going`() = runTest {
        var isRevocationCancelled = false
        val provider = reconnectingProvider {
            try {
                awaitCancellation()
            } finally {
                isRevocationCancelled = true
            }
        }
        val repository = syncRepository(provider = provider, authenticator = RECONNECTING)
        repository.restore {}
        repository.disconnect()
        runCurrent()
        assertFalse(isRevocationCancelled)

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertTrue(isRevocationCancelled)
        assertTrue(provider.connected)
    }

    /** A connected provider whose disconnect answers [revocation], and which stores credentials again when reconnected. */
    private fun reconnectingProvider(revocation: suspend () -> Unit) = FakeSyncProvider(account = TEST_ACCOUNT).apply {
        onDisconnect = revocation
        onCompleteAuthorization = {
            connected = true
            TEST_ACCOUNT
        }
    }

    @Test
    fun `backing out of reconnecting a refused connection keeps it failed`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { throw SyncAuthorizationException("Refused") },
                account = TEST_ACCOUNT,
            ),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()),
        )
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { it is SyncState.ConnectionFailed }

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = true), repository.syncState.value)
    }

    @Test
    fun `cancelling the reconnect of a refused connection keeps it failed`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { throw SyncAuthorizationException("Refused") },
                account = TEST_ACCOUNT,
            ),
            authenticator = FakeSyncAuthenticator(onAuthorize = { awaitCancellation() }),
        )
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { it is SyncState.ConnectionFailed }

        // In the order the view model gives up in: the waiting connection first, then the authorization it started.
        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.value)
        job.cancelAndJoin()
        repository.cancelConnection()

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = true), repository.syncState.value)
    }

    @Test
    fun `cancelling the reconnect of a working connection keeps it connected`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val repository = syncRepository(
            provider = FakeSyncProvider(account = TEST_ACCOUNT),
            authenticator = FakeSyncAuthenticator(onAuthorize = { awaitCancellation() }),
            stateLocalSource = stateLocalSource,
        )
        repository.restore {}

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.value)
        job.cancelAndJoin()
        repository.cancelConnection()

        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertNotNull(stateLocalSource.index)
    }

    @Test
    fun `closing the consent page of a working connection’s reconnect keeps it connected`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(account = TEST_ACCOUNT),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()),
        )
        repository.restore {}

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `giving up the reconnect of a working connection after its tokens went ends disconnected`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(onAuthorize = { awaitCancellation() }),
        )
        repository.restore {}

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        provider.connected = false
        job.cancelAndJoin()
        repository.cancelConnection()

        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `reconnecting a working connection stops the run that is going`() = runTest {
        var isRunStopped = false
        var wasRunStoppedBeforeAuthorizing = false
        val provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT).apply {
            onList = {
                try {
                    awaitCancellation()
                } finally {
                    isRunStopped = true
                }
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(
                onAuthorize = {
                    wasRunStoppedBeforeAuthorizing = isRunStopped
                    awaitCancellation()
                },
            ),
        )
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        runCurrent()
        assertTrue(assertIs<SyncState.Connected>(repository.syncState.value).isSyncing)

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()

        assertTrue(wasRunStoppedBeforeAuthorizing)
        job.cancelAndJoin()
    }

    @Test
    fun `backing out of reconnecting a working connection schedules a run`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()),
        )
        repository.restore {}

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
        assertEquals(0, provider.listCount)
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(1, provider.listCount)
    }

    @Test
    fun `declining the consent page while reconnecting a working connection keeps it connected`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received("campfire://sync?error=access_denied&state=state")),
        )
        repository.restore {}

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertIs<SyncState.Connected>(repository.syncState.value)
        assertTrue(provider.connected)
    }

    @Test
    fun `another account at the consent page resets the index under the run lock`() = runTest {
        val document = indexWithOneSong(accountId = TEST_ACCOUNT.indexKey())
        val stateLocalSource = FakeSyncIndexLocalSource(index = document.encoded())
        val consent = CompletableDeferred<Unit>()
        val runGate = CompletableDeferred<Unit>()
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onCompleteAuthorization = { OTHER_ACCOUNT } }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(
                outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT),
                onAuthorize = { consent.await() },
            ),
            stateLocalSource = stateLocalSource,
        )
        repository.restore {}
        val connecting = async { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        // A run that holds the run lock while it asks for the credentials, as one started a moment earlier would.
        provider.onIsConnected = { runGate.await() }
        repository.synchronize(SyncDeletionPolicy.ASK)
        runCurrent()

        consent.complete(Unit)
        runCurrent()

        assertEquals(document, stateLocalSource.document)
        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.value)
        provider.onIsConnected = {}
        runGate.complete(Unit)
        assertTrue(connecting.await())
        assertEquals(SyncIndexDocument(), stateLocalSource.document)
        assertEquals(OTHER_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `a reconnect whose token exchange cannot reach the service keeps the working connection`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply {
            onCompleteAuthorization = { throw SyncNetworkException("offline") }
        }
        val repository = syncRepository(provider = provider, authenticator = RECONNECTING)
        repository.restore {}

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertFalse(provider.hasForgottenCredentials)
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)
        assertEquals(1, provider.listCount)
    }

    @Test
    fun `a reconnect that fails before its tokens are asked for keeps the working connection and its runs`() = runTest {
        val failures = mapOf(
            "no browser" to FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled("The browser could not be opened.")),
            "refused" to FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received("campfire://sync?error=server_error&state=state")),
            "another's answer" to FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received("campfire://sync?code=c&state=forged")),
            "offline" to FakeSyncAuthenticator(onAuthorize = { throw SyncNetworkException("offline") }),
        )
        failures.forEach { (name, authenticator) ->
            val provider = FakeSyncProvider(account = TEST_ACCOUNT)
            val repository = syncRepository(provider = provider, authenticator = authenticator)
            repository.restore {}

            assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE), name)

            assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value, name).account)
            advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)
            assertEquals(1, provider.listCount, name)
        }
    }

    @Test
    fun `a first connection whose token exchange cannot reach the service still forgets what it stored`() = runTest {
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = { throw SyncNetworkException("offline") }
        }
        val repository = syncRepository(provider = provider, authenticator = RECONNECTING)

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.NETWORK, isStored = false), repository.syncState.value)
        assertTrue(provider.hasForgottenCredentials)
    }

    @Test
    fun `backing out of retrying a connection that never stored credentials ends disconnected`() = runTest {
        val store = FakePendingAuthorizationStore().apply { onWrite = { throw LibraryStorageException("Full") } }
        val provider = FakeSyncProvider().apply { connected = false }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()),
            pendingAuthorizationStore = store,
        )
        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.STORAGE, isStored = false), repository.syncState.value)
        store.onWrite = {}

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `restoring with an unreadable index still shows the account`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(account = TEST_ACCOUNT),
            stateLocalSource = FakeSyncIndexLocalSource(onLoadIndex = { throw LibraryStorageException("Locked") }),
        )

        val result = repository.restore {}

        assertTrue(result.isConnected)
        assertIs<SyncState.Connected>(repository.syncState.value)
    }

    @Test
    fun `restoring again with nothing going starts from the state`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.awaitOutcome()
        val result = repository.restore {}

        assertTrue(result.isConnected)
        assertFalse(result.wasInterrupted)
        assertIs<SyncOutcome.Success>((repository.syncState.value as SyncState.Connected).lastOutcome)
    }

    @Test
    fun `disconnecting right after stopping a run leaves no index behind`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { CompletableDeferred<Unit>().await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }
        repository.cancelSynchronization()
        repository.disconnect()

        assertNull(stateLocalSource.index)
        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `a connection that was redirected away can still be cancelled`() = runTest {
        val store = FakePendingAuthorizationStore()
        val repository = syncRepository(
            provider = FakeSyncProvider(),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Redirected),
            pendingAuthorizationStore = store,
        )

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.first())
        assertNotNull(store.pending)
        repository.cancelConnection()

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertNull(store.pending)
    }

    @Test
    fun `cancelling a connection leaves every other state alone`() = runTest {
        val store = FakePendingAuthorizationStore()
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), pendingAuthorizationStore = store)
        repository.restore {}
        val pending = PendingAuthorization(SyncProviderId.DROPBOX, state = "state", verifier = "verifier", redirectUri = null, isReconnect = false)
        store.pending = pending

        repository.cancelConnection()

        assertIs<SyncState.Connected>(repository.syncState.value)
        assertEquals(pending, store.pending)
    }

    @Test
    fun `a connection whose storage refuses every write ends as a failure`() = runTest {
        val store = FakePendingAuthorizationStore().apply { onWrite = { throw LibraryStorageException("Full") } }
        val repository = syncRepository(provider = FakeSyncProvider().apply { connected = false }, pendingAuthorizationStore = store)

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.STORAGE, isStored = false), repository.syncState.value)
    }

    @Test
    fun `an authorization that ends with a reason reports the connection as failed`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider().apply { connected = false },
            authenticator = FakeSyncAuthenticator(
                outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled("Timed out waiting for the browser."),
            ),
        )

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.UNKNOWN, isStored = false), repository.syncState.value)
    }

    @Test
    fun `a first connection that cannot reach the service fails with nothing stored`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider().apply { connected = false },
            authenticator = FakeSyncAuthenticator(onAuthorize = { throw SyncNetworkException("offline") }),
        )

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.NETWORK, isStored = false), repository.syncState.value)
    }

    @Test
    fun `a failed reconnect whose credentials cannot be read right now still counts them as stored`() = runTest {
        val provider = FakeSyncProvider(
            files = mapOf(song(1) to "One".encodeToByteArray()),
            onDownload = { throw SyncAuthorizationException("Refused") },
            account = TEST_ACCOUNT,
        )
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(
                onAuthorize = { provider.onIsConnected = { throw LibraryStorageException("Keystore busy") } },
                outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled("The browser could not be opened."),
            ),
        )
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { it is SyncState.ConnectionFailed }

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.UNKNOWN, isStored = true), repository.syncState.value)
    }

    @Test
    fun `reconnecting a refused connection that ends with a reason keeps its credentials stored`() = runTest {
        val provider = FakeSyncProvider(
            files = mapOf(song(1) to "One".encodeToByteArray()),
            onDownload = { throw SyncAuthorizationException("Refused") },
            account = TEST_ACCOUNT,
        )
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled("The browser could not be opened.")),
        )
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { it is SyncState.ConnectionFailed }

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.UNKNOWN, isStored = true), repository.syncState.value)
        assertTrue(provider.connected)
    }

    @Test
    fun `a reconnect of a refused connection whose token exchange cannot reach the service keeps it stored`() = runTest {
        val provider = FakeSyncProvider(
            files = mapOf(song(1) to "One".encodeToByteArray()),
            onDownload = { throw SyncAuthorizationException("Refused") },
            account = TEST_ACCOUNT,
        ).apply { onCompleteAuthorization = { throw SyncNetworkException("offline") } }
        val repository = syncRepository(provider = provider, authenticator = RECONNECTING)
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { it is SyncState.ConnectionFailed }

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = true), repository.syncState.value)
        assertFalse(provider.hasForgottenCredentials)
    }

    @Test
    fun `a closed browser is not a failure even when the clean up is`() = runTest {
        val store = FakePendingAuthorizationStore().apply { onWrite = failingAfterFirstWrite() }
        val logger = RecordingLogger()
        val repository = syncRepository(
            provider = FakeSyncProvider(),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()),
            pendingAuthorizationStore = store,
            logger = logger,
        )

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        // Only the kind of the failure, since the message of one that came from the credentials document may quote it.
        val line = logger.lines.single { "pending authorization" in it }
        assertTrue("LibraryStorageException" in line)
        assertFalse("Full" in line)
    }

    @Test
    fun `giving up on a connection whose clean up fails still ends disconnected`() = runTest {
        val store = FakePendingAuthorizationStore().apply { onWrite = failingAfterFirstWrite() }
        val repository = syncRepository(
            provider = FakeSyncProvider(),
            authenticator = FakeSyncAuthenticator(onAuthorize = { awaitCancellation() }),
            pendingAuthorizationStore = store,
        )

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        repository.syncState.first { it is SyncState.Connecting }
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `giving up after the tokens were stored forgets them`() = runTest {
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = {
                connected = true
                awaitCancellation()
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT)),
        )

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        assertTrue(provider.connected)
        job.cancelAndJoin()

        assertTrue(provider.hasForgottenCredentials)
        assertFalse(provider.isConnected())
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertFalse(repository.restore {}.isConnected)
    }

    @Test
    fun `a connection whose index cannot be reset forgets the tokens it stored`() = runTest {
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = {
                connected = true
                TEST_ACCOUNT
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT)),
            stateLocalSource = FakeSyncIndexLocalSource(
                index = """{"accountId":"someone-else"}""",
                onSaveIndex = { throw LibraryStorageException("Full") },
            ),
        )

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.STORAGE, isStored = false), repository.syncState.value)
        assertTrue(provider.hasForgottenCredentials)
    }

    @Test
    fun `credentials that cannot be read right now are reported as that and start nothing`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply {
            onIsConnected = { throw LibraryStorageException("Keystore busy") }
        }
        val repository = syncRepository(provider = provider)

        assertFalse(repository.restore {}.isConnected)

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.STORAGE, isStored = true), repository.syncState.value)
        assertEquals(0, provider.listCount)
    }

    @Test
    fun `a disconnect whose credentials cannot be read still ends disconnected`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        provider.onIsConnected = { throw LibraryStorageException("Keystore busy") }

        repository.disconnect()

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertNull(stateLocalSource.index)
    }

    @Test
    fun `connecting an account whose index belongs to another account starts the index over`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = indexWithOneSong(accountId = "dropbox:someone-else").encoded())
        val repository = syncRepository(
            provider = providerThatConnects(),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT)),
            stateLocalSource = stateLocalSource,
        )

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncIndexDocument(), stateLocalSource.document)
    }

    @Test
    fun `connecting the account the index belongs to again keeps the index`() = runTest {
        val document = indexWithOneSong(accountId = TEST_ACCOUNT.indexKey())
        val stateLocalSource = FakeSyncIndexLocalSource(index = document.encoded())
        val repository = syncRepository(
            provider = providerThatConnects(),
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT)),
            stateLocalSource = stateLocalSource,
        )

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(document, stateLocalSource.document)
    }

    @Test
    fun `a start up that returns from the consent page completes the connection`() = runTest {
        val store = FakePendingAuthorizationStore().apply { pending = PENDING }
        val repository = syncRepository(
            provider = providerThatConnects(),
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
            pendingAuthorizationStore = store,
        )

        val result = repository.restore {}

        assertEquals(SyncRepository.RestoreResult(isConnected = true, wasInterrupted = false), result)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertNull(store.pending)
    }

    @Test
    fun `a returning redirect that does not carry the state the authorization started with stores nothing`() = runTest {
        val store = FakePendingAuthorizationStore().apply { pending = PENDING }
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = { fail("The code was exchanged.") }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = "campfire://sync?code=c&state=forged"),
            pendingAuthorizationStore = store,
        )
        var returned = false

        val result = repository.restore { returned = true }

        assertFalse(result.isConnected)
        assertTrue(returned)
        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.UNKNOWN, isStored = false), repository.syncState.value)
        assertFalse(provider.connected)
        assertNull(store.pending)
    }

    @Test
    fun `a consent page the user declined reports the authorization as refused`() = runTest {
        val store = FakePendingAuthorizationStore().apply { pending = PENDING }
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = { fail("The code was exchanged.") }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = "campfire://sync?error=access_denied&state=state"),
            pendingAuthorizationStore = store,
        )

        assertFalse(repository.restore {}.isConnected)

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = false), repository.syncState.value)
        assertFalse(provider.connected)
        assertNull(store.pending)
    }

    @Test
    fun `a reconnect of a working connection that does not go through at a later start stays connected and syncs`() = runTest {
        val answers = mapOf(
            "declined" to "campfire://sync?error=access_denied&state=state",
            "refused" to "campfire://sync?error=server_error&state=state",
            "offline" to TEST_REDIRECT,
        )
        answers.forEach { (name, redirect) ->
            val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply {
                onCompleteAuthorization = { throw SyncNetworkException("offline") }
            }
            val store = FakePendingAuthorizationStore()
            val stateLocalSource = FakeSyncIndexLocalSource(index = indexWithOneSong(accountId = TEST_ACCOUNT.indexKey()).encoded())
            leaveForConsentPage(provider, store, stateLocalSource)
            val repository = syncRepository(
                provider = provider,
                authenticator = FakeSyncAuthenticator(pendingRedirect = redirect),
                pendingAuthorizationStore = store,
                stateLocalSource = stateLocalSource,
            )
            val listCount = provider.listCount
            var isReconnect = false

            assertFalse(repository.restore { isReconnect = it }.isConnected, name)
            assertTrue(isReconnect, name)

            val connected = assertIs<SyncState.Connected>(repository.syncState.value, name)
            assertEquals(TEST_ACCOUNT, connected.account, name)
            assertEquals(5, connected.lastSyncedAt, name)
            assertFalse(provider.hasForgottenCredentials, name)
            assertNull(store.pending, name)
            advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)
            assertEquals(listCount + 1, provider.listCount, name)
        }
    }

    @Test
    fun `declining the reconnect of a refused connection at a later start keeps it failed`() = runTest {
        val provider = FakeSyncProvider(account = null)
        val store = FakePendingAuthorizationStore()
        leaveForConsentPage(provider, store, FakeSyncIndexLocalSource())
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = "campfire://sync?error=access_denied&state=state"),
            pendingAuthorizationStore = store,
        )

        assertFalse(repository.restore {}.isConnected)

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = true), repository.syncState.value)
    }

    /** What Android hands over again when a finished task is reopened from the recents. */
    @Test
    fun `a spent redirect with no authorization waiting still restores the connected account`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(account = TEST_ACCOUNT),
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
        )
        var returned = false

        val result = repository.restore { returned = true }

        assertEquals(SyncRepository.RestoreResult(isConnected = true, wasInterrupted = false), result)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertFalse(returned)
    }

    @Test
    fun `a start up finishing a consent page’s answer shows connecting meanwhile`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repository = syncRepository(
            provider = FakeSyncProvider().apply {
                connected = false
                onCompleteAuthorization = {
                    gate.await()
                    connected = true
                    TEST_ACCOUNT
                }
            },
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
            pendingAuthorizationStore = FakePendingAuthorizationStore().apply { pending = PENDING },
        )
        var returned = false

        val restoring = async { repository.restore { returned = true } }
        runCurrent()

        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.value)
        assertTrue(returned)
        gate.complete(Unit)
        runCurrent()
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertTrue(restoring.await().isConnected)
    }

    @Test
    fun `cancelling while start up finishes a consent page’s answer ends disconnected and keeps nothing`() = runTest {
        val store = FakePendingAuthorizationStore().apply { pending = PENDING }
        val provider = FakeSyncProvider().apply {
            connected = false
            onCompleteAuthorization = {
                // A provider stores the tokens before it asks whose they are.
                connected = true
                awaitCancellation()
            }
        }
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(pendingRedirect = TEST_REDIRECT),
            pendingAuthorizationStore = store,
        )

        val restoring = async { repository.restore {} }
        runCurrent()
        repository.cancelConnection()

        assertFalse(restoring.await().isConnected)
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertTrue(provider.hasForgottenCredentials)
        assertNull(store.pending)
    }

    @Test
    fun `a start up without a consent page’s answer never shows connecting and never calls back`() = runTest {
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT))
        val states = mutableListOf<SyncState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.syncState.collect { states += it } }
        var returned = false

        assertTrue(repository.restore { returned = true }.isConnected)

        assertFalse(returned)
        assertTrue(states.none { it is SyncState.Connecting })
    }

    /** Restores what [provider] holds and connects it again on a platform the consent page replaces, as the web is. */
    private suspend fun TestScope.leaveForConsentPage(provider: FakeSyncProvider, store: FakePendingAuthorizationStore, stateLocalSource: FakeSyncIndexLocalSource) {
        val repository = syncRepository(
            provider = provider,
            authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Redirected),
            pendingAuthorizationStore = store,
            stateLocalSource = stateLocalSource,
        )
        repository.restore {}
        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))
    }

    /** A provider with nothing stored, which [TEST_ACCOUNT]'s credentials are stored in once a code is exchanged. */
    private fun providerThatConnects() = FakeSyncProvider().apply {
        connected = false
        onCompleteAuthorization = {
            connected = true
            TEST_ACCOUNT
        }
    }

    private fun indexWithOneSong(accountId: String) = SyncIndexDocument(
        providerId = SyncProviderId.DROPBOX.id,
        accountId = accountId,
        lastSyncedAt = 5,
        entries = mapOf(song(1).path to SyncIndexDocument.Entry(localHash = "hash", remoteRevision = "r1")),
    )

    /** A storage that takes the pending authorization and then refuses to let go of it. */
    private fun failingAfterFirstWrite(): () -> Unit {
        var writeCount = 0
        return { if (++writeCount > 1) throw LibraryStorageException("Full") }
    }

    private companion object {

        /** The authorization [FakeSyncProvider] starts, as it is written down before the consent page opens. */
        val PENDING = PendingAuthorization(SyncProviderId.DROPBOX, state = "state", verifier = "verifier", redirectUri = null, isReconnect = false)

        /** A consent page that answers yes at once, for connecting again after a disconnect. */
        val RECONNECTING = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Received(TEST_REDIRECT))

        /** Somebody else's account, chosen at the consent page of a reconnect. */
        val OTHER_ACCOUNT = TEST_ACCOUNT.copy(id = "dbid:2", displayName = "Someone else")

        /** How far past a deadline the clock is moved, so that the work due then has run. */
        val MARGIN = 100.milliseconds
    }
}
