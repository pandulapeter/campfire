/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.update

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.source.remote.implementation.USER_AGENT
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.configureClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LatestVersionRemoteSourceTest {

    @Test
    fun `the request names the platform and the version in its path and carries nothing else`() = runTest {
        val requests = mutableListOf<HttpRequestData>()
        val version = source { request ->
            requests += request
            respond("""{"version": "5.8.3"}""", HttpStatusCode.OK)
        }.loadLatestVersion(UpdatePlatform.MACOS, "5.8.2")

        assertEquals(LatestVersionAnswer.Version("5.8.3"), version)
        assertEquals("https://campfire-songbook.com/latest/macos/5.8.2.json", requests.single().url.toString())
        assertEquals("", requests.single().url.encodedQuery)
    }

    @Test
    fun `keys the answer may gain later are ignored`() {
        assertEquals(LatestVersionAnswer.Version("5.9.0"), latestVersionOf("""{"version": "5.9.0", "minimum": "5.0.0", "notes": {"en": "…"}}"""))
    }

    @Test
    fun `an answer names the oldest operating system its version installs on`() {
        assertEquals(LatestVersionAnswer.Version("6.4.0", minimumOs = "16.0"), latestVersionOf("""{"version": "6.4.0", "minimumOs": "16.0"}"""))
        assertEquals(LatestVersionAnswer.Version("6.4.0"), latestVersionOf("""{"version": "6.4.0", "minimumOs": ""}"""))
    }

    @Test
    fun `an answer without a version or that is no JSON is no answer`() {
        assertNull(latestVersionOf("""{"latest": "5.9.0"}"""))
        assertNull(latestVersionOf("""{"version": ""}"""))
        assertNull(latestVersionOf("<html><body>Sign in to the network</body></html>"))
        assertNull(latestVersionOf("[".repeat(1_000)))
    }

    @Test
    fun `a refusal an error and an unreadable body are answers naming no version`() = runTest {
        assertEquals(
            LatestVersionAnswer.NoVersion,
            source { _ -> respond("Not found", HttpStatusCode.NotFound) }.loadLatestVersion(UpdatePlatform.LINUX, "5.8.4"),
        )
        assertEquals(
            LatestVersionAnswer.NoVersion,
            source { _ -> respond("Bad gateway", HttpStatusCode.BadGateway) }.loadLatestVersion(UpdatePlatform.LINUX, "5.8.4"),
        )
        assertEquals(
            LatestVersionAnswer.NoVersion,
            source { _ -> respond("<html>Sign in to the network</html>", HttpStatusCode.OK) }.loadLatestVersion(UpdatePlatform.LINUX, "5.8.4"),
        )
    }

    @Test
    fun `a transport failure is no answer`() = runTest {
        assertEquals(
            LatestVersionAnswer.Unreachable,
            source { _ -> throw IllegalStateException("No route to host") }.loadLatestVersion(UpdatePlatform.LINUX, "5.8.2"),
        )
    }

    @Test
    fun `an answer that never arrives is given up on within seconds`() = runTest {
        assertEquals(LatestVersionAnswer.Unreachable, source { _ -> awaitCancellation() }.loadLatestVersion(UpdatePlatform.WINDOWS, "5.8.2"))
        assertTrue(currentTime <= 10_000L)
    }

    /** Built on the test's scheduler, engine included, so that the timeout is measured in virtual time. */
    private fun TestScope.source(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = LatestVersionRemoteSourceImpl(
        httpClientHolder = HttpClientHolder(dispatcher = StandardTestDispatcher(testScheduler)) {
            HttpClient(MockEngine.create {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler(handler)
            }) { configureClient(userAgent = USER_AGENT, hasSocketTimeout = true) }
        },
        logger = Logger {},
    )
}
