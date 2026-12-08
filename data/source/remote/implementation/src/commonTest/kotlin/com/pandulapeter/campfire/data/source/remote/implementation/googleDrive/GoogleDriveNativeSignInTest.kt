/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.implementation.auth.PlatformAuthorization
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.httpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

/**
 * Android's sign-in, through the platform's accounts: no refresh token, the account pinned by its address, every token
 * asked of the platform, renewed near its hour or once after a refusal, and a grant gone read as a refusal.
 */
class GoogleDriveNativeSignInTest {

    private val drive = FakeDrive()
    private val storage = FakeDriveCredentials(null)
    private val platform = FakePlatformAuthorization()
    private val time = TestTimeSource()

    @Test
    fun `a native sign-in stores the account it names and nothing to renew from`() = runTest {
        val provider = provider()

        val account = provider.completeNativeAuthorization(accessToken = "granted", grantedScopes = listOf(SCOPE))

        assertEquals(expected = "fake-permission-id", actual = account.id)
        assertTrue(provider.isConnected())
        assertEquals(expected = account, actual = provider.storedAccount())
        assertEquals(expected = emptyList(), actual = drive.tokenRequests)
        // A provider signing in in a browser over the same storage finds no refresh token to call a connection.
        assertFalse(drive.provider(storage).isConnected())
    }

    @Test
    fun `a native grant without access to the app’s files stores nothing`() = runTest {
        assertFailsWith<SyncAuthorizationException> { provider().completeNativeAuthorization(accessToken = "granted", grantedScopes = listOf("openid")) }
        assertNull(storage.loadSyncCredentials())
    }

    @Test
    fun `every call asks the platform for the connected account’s token`() = runTest {
        val provider = connected()

        provider.list()

        assertEquals(expected = listOf(ACCOUNT_EMAIL), actual = platform.asked.distinct())
    }

    @Test
    fun `a token near its hour is asked for again`() = runTest {
        val provider = connected()
        provider.list()
        val asked = platform.asked.size

        provider.list()
        assertEquals(expected = asked, actual = platform.asked.size)
        time += 46.minutes
        provider.list()

        assertEquals(expected = asked + 1, actual = platform.asked.size)
    }

    @Test
    fun `a refused token is cleared and asked for once more`() = runTest {
        val provider = connected()
        drive.refusedTokens += "token-1"

        provider.list()

        assertEquals(expected = listOf("token-1"), actual = platform.cleared)
    }

    @Test
    fun `a grant gone during a run is a refusal`() = runTest {
        val provider = connected()
        platform.isGranted = false

        assertFailsWith<SyncAuthorizationException> { provider.list() }
    }

    @Test
    fun `play services that cannot answer are the network`() = runTest {
        val provider = connected()
        platform.failure = SyncNetworkException("Play services are updating.")

        assertFailsWith<SyncNetworkException> { provider.list() }
    }

    @Test
    fun `a native disconnect clears the token and sends nothing`() = runTest {
        val provider = connected()
        provider.list()
        val sent = drive.requests.size

        assertNull(provider.disconnect())

        assertEquals(expected = sent, actual = drive.requests.size)
        assertEquals(expected = 1, actual = platform.cleared.size)
        assertFalse(provider.isConnected())
    }

    private suspend fun connected() = provider().also { it.completeNativeAuthorization(accessToken = "granted", grantedScopes = listOf(SCOPE)) }

    private fun provider() = GoogleDriveSyncProvider(
        httpClientHolder = HttpClientHolder(dispatcher = Dispatchers.Default, create = { drive.httpClient() }),
        credentialsStore = SyncCredentialsStore(storage, Logger.Standard),
        configuration = GoogleDriveConfiguration(
            clientId = "",
            clientSecret = null,
            apiKey = "test-key",
            redirect = null,
            collections = LibraryCollections.all,
            maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
            documentMerges = FolderDocumentMerges.None,
        ),
        logger = Logger.Standard,
        timeSource = time,
        platformAuthorization = platform,
    )

    /** Identity Services as a test drives it: a token numbered per answer, for the account asked. */
    private class FakePlatformAuthorization : PlatformAuthorization {

        var isGranted = true
        var failure: Exception? = null
        val asked = mutableListOf<String>()
        val cleared = mutableListOf<String>()

        override val isAvailable = true

        override suspend fun token(scopes: List<String>, account: String): String? {
            failure?.let { throw it }
            asked += account
            return if (isGranted) "token-${asked.size}" else null
        }

        override suspend fun clearToken(token: String) {
            cleared += token
        }
    }

    private companion object {
        const val SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val ACCOUNT_EMAIL = "test@example.com"
    }
}
