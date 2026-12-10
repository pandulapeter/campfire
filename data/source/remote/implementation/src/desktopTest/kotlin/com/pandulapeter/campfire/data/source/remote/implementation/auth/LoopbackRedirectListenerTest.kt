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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SystemBrowser
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.SyncRedirectScheme
import com.pandulapeter.campfire.data.source.remote.implementation.campfireDropboxConfiguration
import java.io.OutputStream
import java.io.PrintWriter
import java.net.Socket
import java.net.SocketException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The desktop's loopback listener, which is the one authenticator whose behaviour is not a straight line: `accept`
 * blocks a thread and notices neither a cancelled coroutine nor an interrupt, so giving up on an authorization has
 * to close the socket underneath it. Getting that wrong leaves the port held and the user unable to try again, and
 * it is invisible until somebody actually cancels - which is what these cover.
 *
 * No browser is opened: the [com.pandulapeter.campfire.data.model.sync.SystemBrowser] is injected, which is the
 * reason this seam exists. Each listener binds a port of the operating system's choosing, so nothing here depends on
 * the registered port being free.
 */
class LoopbackRedirectListenerTest {

    @Test
    fun `campfire listens for dropbox on the address registered with it`() {
        val redirect = campfireDropboxConfiguration(appKey = "test-app-key", scheme = SyncRedirectScheme.Default).redirect
        assertEquals(expected = "http://127.0.0.1:53682", actual = loopbackRedirectUri(redirect.desktopPort))
    }

    @Test
    fun `a redirect on port 0 names the port the system picked`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        try {
            assertTrue(port > 0, "The redirect URI names port $port rather than the one listened on.")
            assertEquals(expected = loopbackRedirectUri(port), actual = "http://127.0.0.1:$port")
            assertTrue(isPortOpen(port), "The socket the service redirects to is not listening.")
        } finally {
            authenticator.close(port)
        }
    }

    /** The bug this exists for: cancelling used to leave the thread blocked and the port held for five minutes. */
    @Test
    fun `cancelling the authorization releases the port`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val authorization = async(start = CoroutineStart.UNDISPATCHED) { authenticator.authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        // `accept` has to actually be blocking, which is the state the cancellation has to reach.
        awaitAccept(isBlocking = true)
        assertTrue(isPortOpen(port), "The socket should still be listening while the authorization waits.")

        authorization.cancel()
        withTimeout(5_000) {
            while (isPortOpen(port)) {
                delay(50)
            }
        }
        assertFalse(isPortOpen(port), "The port is still held after the authorization was cancelled.")
    }

    /** And the ordinary path still works: the browser's request comes back as the redirect it carries. */
    @Test
    fun `a redirect delivered to the socket is returned`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val authorization = async(start = CoroutineStart.UNDISPATCHED) { authenticator.authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        awaitAccept(isBlocking = true)
        Socket("127.0.0.1", port).use { socket ->
            PrintWriter(socket.getOutputStream(), true).apply {
                print("GET /?code=abc123&state=deadbeef HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                flush()
            }
            socket.getInputStream().readBytes().decodeToString()
        }.let { response ->
            assertTrue(response.contains("Vissza a Campfire-höz"), "The page does not carry the title it was given.")
            assertTrue(response.contains("Bezárhatod"), "The page does not carry the message it was given.")
        }
        val outcome = withTimeout(5_000) { authorization.await() }
        assertEquals(
            expected = SyncAuthenticator.AuthorizationOutcome.Received("http://127.0.0.1:$port/?code=abc123&state=deadbeef"),
            actual = outcome,
        )
        assertFalse(isPortOpen(port), "The port should be released once the redirect has arrived.")
    }

    /**
     * Browsers connect twice for one navigation and may never write on the second connection. The one that arrives
     * first must not be taken for the redirect, or the real one waits in the backlog until the idle one gives up.
     */
    @Test
    fun `a connection that sends nothing does not keep the redirect from being read`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val authorization = async(start = CoroutineStart.UNDISPATCHED) { authenticator.authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        awaitAccept(isBlocking = true)
        val idle = Socket("127.0.0.1", port)
        // Taken off the backlog before the redirect connects, the way the browser's speculative connection comes first.
        awaitAccept(isBlocking = false)
        Socket("127.0.0.1", port).use { socket ->
            PrintWriter(socket.getOutputStream(), true).apply {
                print("GET /?code=abc123&state=deadbeef HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                flush()
            }
            // The idle connection goes away the way a browser's does, which is what lets the listener move on to
            // the one that has been waiting with the redirect on it.
            idle.close()
            socket.getInputStream().readBytes().decodeToString()
        }.let { response ->
            assertTrue(response.contains("Vissza a Campfire-höz"), "The redirect was not answered with the completion page.")
        }
        val outcome = withTimeout(5_000) { authorization.await() }
        assertEquals(
            expected = SyncAuthenticator.AuthorizationOutcome.Received("http://127.0.0.1:$port/?code=abc123&state=deadbeef"),
            actual = outcome,
        )
        assertFalse(isPortOpen(port), "The port should be released once the redirect has arrived.")
    }

    /** A probe that is reset instead of closed politely, which Linux does to one dropped with data unread. */
    @Test
    fun `a connection that is reset does not end the authorization`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val authorization = async(start = CoroutineStart.UNDISPATCHED) { authenticator.authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        awaitAccept(isBlocking = true)
        Socket("127.0.0.1", port).use { it.setSoLinger(true, 0) }
        Socket("127.0.0.1", port).use { socket ->
            PrintWriter(socket.getOutputStream(), true).apply {
                print("GET /?code=abc123&state=deadbeef HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                flush()
            }
            socket.getInputStream().transferTo(OutputStream.nullOutputStream())
        }
        assertEquals(
            expected = SyncAuthenticator.AuthorizationOutcome.Received("http://127.0.0.1:$port/?code=abc123&state=deadbeef"),
            actual = withTimeout(5_000) { authorization.await() },
        )
    }

    /**
     * The code is what matters: a browser that hangs up before it is shown the completion page has still delivered it.
     * It hangs up with an ordinary close, not a reset: Windows throws away what a reset connection had received but not
     * yet been read, so a reset would race the request itself rather than the page. The page is too large for the
     * buffers, so writing it fails on every platform once the closed side answers it with a reset.
     */
    @Test
    fun `a redirect is returned even when the browser leaves before the page is written`() = runBlocking {
        val authenticator = listener(systemBrowser = { true })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val largePage = COMPLETION_PAGE.copy(message = "Bezárhatod ezt a lapot. ".repeat(200_000))
        val authorization = async(start = CoroutineStart.UNDISPATCHED) { authenticator.authorize("https://example.com/authorize", ANY_PORT, largePage) }
        awaitAccept(isBlocking = true)
        Socket("127.0.0.1", port).use { socket ->
            PrintWriter(socket.getOutputStream(), true).apply {
                print("GET /?code=abc123&state=deadbeef HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                flush()
            }
        }
        assertEquals(
            expected = SyncAuthenticator.AuthorizationOutcome.Received("http://127.0.0.1:$port/?code=abc123&state=deadbeef"),
            actual = withTimeout(5_000) { authorization.await() },
        )
    }

    /**
     * A browser that never opened means nothing will ever arrive: waiting out the five minute timeout for it is
     * telling the user nothing for five minutes.
     */
    @Test
    fun `an authorization whose browser could not be opened ends at once`() = runBlocking {
        val authenticator = listener(systemBrowser = { false })
        val port = authenticator.prepareRedirectUri(ANY_PORT).port()
        val outcome = withTimeout(5_000) { authenticator.authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        assertIs<SyncAuthenticator.AuthorizationOutcome.Cancelled>(outcome)
        assertNotNull(outcome.message, "A browser that could not be opened is a failure, not the user backing out.")
        withTimeout(5_000) { while (isPortOpen(port)) delay(50) }
    }

    /**
     * Waits until the listener is, or is no longer, blocked in `accept`, found from the threads' stacks: a probe of the
     * port itself would be a connection the listener has to accept and answer, which is exactly what is being waited for.
     * Any thread counts, so the previous test's, still unwinding from its closed socket, can answer for this one's: each
     * authorization is therefore started undispatched, so that it has begun before anything here can cancel it.
     */
    private suspend fun awaitAccept(isBlocking: Boolean) = withTimeout(5_000) {
        while (isAcceptBlocking() != isBlocking) delay(10)
    }

    private fun isAcceptBlocking() = Thread.getAllStackTraces().values.any { stack ->
        stack.any { frame -> frame.className == "java.net.ServerSocket" && frame.methodName == "accept" }
    }

    /**
     * A probe that lands while the listener is closing is reset rather than refused, since Linux drops the connection
     * still waiting in the closing socket's queue; either way nothing listens on the port any more.
     */
    private fun isPortOpen(port: Int) = try {
        Socket("127.0.0.1", port).close()
        true
    } catch (exception: SocketException) {
        false
    }

    private fun listener(systemBrowser: SystemBrowser) = LoopbackRedirectListener(
        systemBrowser = systemBrowser,
        logger = Logger.Standard,
    )

    private fun String.port() = substringAfterLast(':').toInt()

    /** Only needed by the test that never starts an authorization, since [LoopbackRedirectListener.authorize] closes its own socket. */
    private suspend fun LoopbackRedirectListener.close(port: Int) {
        val authorization = kotlinx.coroutines.CoroutineScope(kotlin.coroutines.EmptyCoroutineContext)
            .async(start = CoroutineStart.UNDISPATCHED) { authorize("https://example.com/authorize", ANY_PORT, COMPLETION_PAGE) }
        awaitAccept(isBlocking = true)
        authorization.cancel()
        withTimeout(5_000) {
            while (isPortOpen(port)) {
                delay(50)
            }
        }
    }

    private companion object {
        /** A redirect on port 0, so that the system picks a free port and no test holds a registered one. */
        val ANY_PORT = OAuthRedirectConfiguration(scheme = "notes", host = "signin", desktopPort = 0)

        /** In Hungarian on purpose: the page is rendered from what it is handed, not from anything built in. */
        val COMPLETION_PAGE = AuthorizationCompletionPage(
            title = "Vissza a Campfire-höz",
            message = "Bezárhatod ezt a lapot, és visszatérhetsz az alkalmazásba.",
        )
    }
}
