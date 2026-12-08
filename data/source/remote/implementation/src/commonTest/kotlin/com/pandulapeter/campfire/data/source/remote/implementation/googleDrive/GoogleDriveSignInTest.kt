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

import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationResponse
import com.pandulapeter.campfire.data.source.remote.api.sync.model.redirectParameters
import com.pandulapeter.campfire.data.source.remote.implementation.crypto.Pkce
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Signing in with a consent page (iOS, the desktop, the web): the request, the exchange, and what a disconnect sends. */
class GoogleDriveSignInTest {

    private val drive = FakeDrive()
    private val storage = FakeDriveCredentials(null)

    @Test
    fun `the authorization url asks for the app’s files offline with a fresh consent`() {
        val request = drive.provider(storage).buildAuthorizationRequest(REDIRECT_URI)
        val parameters = redirectParameters(request.authorizationUrl)

        assertTrue(request.authorizationUrl.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"))
        assertEquals(expected = "test-client", actual = parameters["client_id"])
        assertEquals(expected = "code", actual = parameters["response_type"])
        assertEquals(expected = "https://www.googleapis.com/auth/drive.file", actual = parameters["scope"])
        assertEquals(expected = "offline", actual = parameters["access_type"])
        assertEquals(expected = "consent", actual = parameters["prompt"])
        assertEquals(expected = Pkce.createChallenge(request.verifier), actual = parameters["code_challenge"])
        assertEquals(expected = "S256", actual = parameters["code_challenge_method"])
        assertEquals(expected = request.state, actual = parameters["state"])
        assertEquals(expected = REDIRECT_URI, actual = parameters["redirect_uri"])
    }

    @Test
    fun `the exchange carries the client’s secret where it has one`() = runTest {
        drive.provider(storage, clientSecret = "test-secret").completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)

        val form = drive.tokenRequests.single()
        assertEquals(expected = "authorization_code", actual = form["grant_type"])
        assertEquals(expected = "test-secret", actual = form["client_secret"])
        assertEquals(expected = "verifier", actual = form["code_verifier"])
        assertEquals(expected = REDIRECT_URI, actual = form["redirect_uri"])
    }

    @Test
    fun `the exchange of a client without a secret sends none`() = runTest {
        drive.provider(storage).completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)

        assertFalse("client_secret" in drive.tokenRequests.single())
    }

    @Test
    fun `a rate limit while the account is asked is waited out`() = runTest {
        var refusals = 1
        drive.answerInstead = { request ->
            FakeDriveError(403, "userRateLimitExceeded").takeIf { request.path.endsWith("/about") && refusals-- > 0 }
        }

        val account = drive.provider(storage).completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)

        assertEquals(expected = account, actual = drive.provider(storage).storedAccount())
    }

    @Test
    fun `a disconnect forgets and sends nothing`() = runTest {
        val provider = drive.provider(storage)
        provider.completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)
        val sent = drive.requests.size

        assertNull(provider.disconnect())

        assertEquals(expected = sent, actual = drive.requests.size)
        assertEquals(expected = 0, actual = drive.tokenRequests.count { it["grant_type"] != "authorization_code" })
        assertFalse(provider.isConnected())
    }

    @Test
    fun `a connection made in the same process reads the folder again before addressing a file by name`() = runTest {
        val provider = drive.provider(storage)
        provider.completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)
        provider.list()

        provider.completeAuthorization(RESPONSE, verifier = "verifier", redirectUri = REDIRECT_URI)
        val sent = drive.requests.size
        provider.downloadDocument("preferences.json")

        assertTrue(drive.requests.drop(sent).any { it.path.endsWith("/files") && it.parameters["q"] != null })
    }

    private companion object {
        const val REDIRECT_URI = "http://127.0.0.1:41234"
        val RESPONSE = RemoteAuthorizationResponse(code = "code", state = "state")
    }
}
