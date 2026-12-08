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

import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.sync.implementation.FakePendingAuthorizationStore
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncAuthenticator
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.NATIVE_SCOPE
import com.pandulapeter.campfire.data.sync.implementation.TEST_ACCOUNT
import com.pandulapeter.campfire.data.sync.implementation.TEST_COMPLETION_PAGE
import com.pandulapeter.campfire.data.sync.implementation.encoded
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.indexKey
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A provider that signs in through the platform's own accounts (Google Drive on Android): no redirect, no consent page in
 * a browser, nothing written down, and the same states as every other way of connecting.
 */
class SyncConnectionManagerNativeTest {

    private val provider = FakeSyncProvider(redirect = null).apply {
        connected = false
        onCompleteAuthorization = {
            connected = true
            TEST_ACCOUNT
        }
    }

    @Test
    fun `a native sign-in asks the platform and hands its grant to the provider`() = runTest {
        val authenticator = FakeSyncAuthenticator(outcome = GRANTED)
        val pending = FakePendingAuthorizationStore()
        val repository = syncRepository(provider = provider, authenticator = authenticator, pendingAuthorizationStore = pending)

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(listOf(listOf(NATIVE_SCOPE)), authenticator.nativeRequests)
        assertEquals(emptyList(), authenticator.preparedRedirects)
        assertEquals(listOf("token"), provider.nativeGrants)
        assertNull(pending.pending)
        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
    }

    @Test
    fun `backing out of the platform’s consent ends disconnected`() = runTest {
        val repository = syncRepository(provider = provider, authenticator = FakeSyncAuthenticator(outcome = SyncAuthenticator.AuthorizationOutcome.Cancelled()))

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertEquals(emptyList(), provider.nativeGrants)
    }

    @Test
    fun `cancelling a native reconnect of a working connection keeps it connected`() = runTest {
        val connected = FakeSyncProvider(account = TEST_ACCOUNT, redirect = null)
        val repository = syncRepository(provider = connected, authenticator = FakeSyncAuthenticator(onAuthorize = { awaitCancellation() }))
        repository.restore {}

        val job = launch { repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE) }
        runCurrent()
        assertEquals(SyncState.Connecting(SyncProviderId.DROPBOX), repository.syncState.value)
        job.cancelAndJoin()
        repository.cancelConnection()

        assertEquals(TEST_ACCOUNT, assertIs<SyncState.Connected>(repository.syncState.value).account)
        assertFalse(connected.hasForgottenCredentials)
    }

    @Test
    fun `a native sign-in with another account starts the index over`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = indexWithOneSong(accountId = "dropbox:someone-else").encoded())
        val repository = syncRepository(provider = provider, authenticator = FakeSyncAuthenticator(outcome = GRANTED), stateLocalSource = stateLocalSource)

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncIndexDocument(), stateLocalSource.document)
    }

    @Test
    fun `a native sign-in with the account the index belongs to keeps the index`() = runTest {
        val document = indexWithOneSong(accountId = TEST_ACCOUNT.indexKey())
        val stateLocalSource = FakeSyncIndexLocalSource(index = document.encoded())
        val repository = syncRepository(provider = provider, authenticator = FakeSyncAuthenticator(outcome = GRANTED), stateLocalSource = stateLocalSource)

        assertTrue(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(document, stateLocalSource.document)
    }

    @Test
    fun `a grant the provider refuses fails the connection and keeps nothing`() = runTest {
        provider.onCompleteAuthorization = {
            provider.connected = true
            throw SyncAuthorizationException("No access to the app’s files.")
        }
        val repository = syncRepository(provider = provider, authenticator = FakeSyncAuthenticator(outcome = GRANTED))

        assertFalse(repository.connect(SyncProviderId.DROPBOX, TEST_COMPLETION_PAGE))

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = false), repository.syncState.value)
        assertTrue(provider.hasForgottenCredentials)
    }

    private fun indexWithOneSong(accountId: String) = SyncIndexDocument(
        providerId = SyncProviderId.DROPBOX.id,
        accountId = accountId,
        lastSyncedAt = 5,
        entries = mapOf(song(1).path to SyncIndexDocument.Entry(localHash = "hash", remoteRevision = "r1")),
    )

    private companion object {
        val GRANTED = SyncAuthenticator.AuthorizationOutcome.Granted(accessToken = "token", grantedScopes = listOf(NATIVE_SCOPE))
    }
}
