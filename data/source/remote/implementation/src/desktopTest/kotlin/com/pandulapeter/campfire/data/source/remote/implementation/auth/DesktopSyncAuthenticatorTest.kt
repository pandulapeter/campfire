/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.auth

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The desktop listens on the port the provider's redirect names, whichever app or service it is configured for. */
class DesktopSyncAuthenticatorTest {

    @Test
    fun `listens on the port the provider’s redirect names`() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val redirect = OAuthRedirectConfiguration(scheme = "notes", host = "signin", desktopPort = port)
        val authenticator = DesktopSyncAuthenticator(systemBrowser = { false }, logger = Logger.Standard)
        assertEquals(expected = "http://127.0.0.1:$port", actual = authenticator.prepareRedirectUri(redirect))
        assertTrue(runCatching { Socket("127.0.0.1", port).close() }.isSuccess, "Nothing listens on the configured port.")
        // A browser that cannot be opened ends the authorization at once, which releases the port.
        authenticator.authorize("https://example.com/authorize", redirect, AuthorizationCompletionPage(title = "Done", message = "Close this tab."))
        Unit
    }

    @Test
    fun `listens on a port the system picks where any loopback port will do`() = runBlocking {
        // Google's desktop clients take any loopback port: a redirect of no scheme of its own, as Google Drive's is.
        val redirect = OAuthRedirectConfiguration(scheme = "com.googleusercontent.apps.test", host = "", desktopPort = 0, path = "/oauth2redirect")
        val authenticator = DesktopSyncAuthenticator(systemBrowser = { false }, logger = Logger.Standard)
        val uri = assertNotNull(authenticator.prepareRedirectUri(redirect))
        val port = uri.substringAfterLast(':').toInt()
        assertEquals(expected = "http://127.0.0.1:$port", actual = uri)
        assertTrue(port > 0)
        assertTrue(runCatching { Socket("127.0.0.1", port).close() }.isSuccess, "Nothing listens on the port the URI names.")
        authenticator.authorize("https://example.com/authorize", redirect, AuthorizationCompletionPage(title = "Done", message = "Close this tab."))
        Unit
    }
}
