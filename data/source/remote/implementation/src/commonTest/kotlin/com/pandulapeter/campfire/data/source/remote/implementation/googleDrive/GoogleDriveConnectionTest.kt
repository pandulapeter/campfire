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

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationResponse
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Completing a sign-in: the exchange, the scope, and the account, stored together or not at all. */
class GoogleDriveConnectionTest {

    private val drive = FakeDrive()
    private val storage = FakeDriveCredentials(null)

    @Test
    fun `a connection stores the account with its tokens`() = runTest {
        val account = complete()
        assertEquals(expected = "fake-permission-id", actual = account.id)
        assertEquals(expected = account, actual = drive.provider(storage).storedAccount())
    }

    @Test
    fun `a grant without access to the app’s files stores nothing`() = runTest {
        drive.grantedScope = "openid"
        assertFailsWith<SyncAuthorizationException> { complete() }
        assertNull(storage.loadSyncCredentials())
    }

    @Test
    fun `a connection whose account cannot be read stores nothing`() = runTest {
        drive.answerInstead = { request -> FakeDriveError(503, "backendError").takeIf { request.path.endsWith("/about") } }
        assertFailsWith<SyncNetworkException> { complete() }
        assertNull(storage.loadSyncCredentials())
    }

    private suspend fun complete() = drive.provider(storage).completeAuthorization(
        response = RemoteAuthorizationResponse(code = "code", state = "state"),
        verifier = "verifier",
        redirectUri = null,
    )
}
