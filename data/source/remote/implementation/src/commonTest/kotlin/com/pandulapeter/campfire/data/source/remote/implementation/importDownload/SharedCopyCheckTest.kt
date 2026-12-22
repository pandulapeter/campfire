/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.importDownload

import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.configureClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class SharedCopyCheckTest {

    private val copy = ByteArray(500) { it.toByte() }

    @Test
    fun `a Dropbox copy is told by its size and its end alone`() = runTest {
        var asked: String? = null
        val check = source { request ->
            asked = request.headers[HttpHeaders.Range]
            respondEnd(copy, 100)
        }.checkSharedCopy(LINK, endSize = 100)

        assertEquals("bytes=-100", asked)
        assertEquals(SharedCopyCheck.Version(SharedCopyCheck.versionOf(size = 500, end = copy.copyOfRange(400, 500))), check)
    }

    @Test
    fun `another end of the same size is another version`() = runTest {
        val changed = copy.copyOf().also { it[450] = 0 }

        assertNotEquals(
            assertIs<SharedCopyCheck.Version>(source { respondEnd(copy, 100) }.checkSharedCopy(LINK, endSize = 100)),
            assertIs<SharedCopyCheck.Version>(source { respondEnd(changed, 100) }.checkSharedCopy(LINK, endSize = 100)),
        )
    }

    @Test
    fun `a copy smaller than the end asked for is answered whole`() = runTest {
        assertEquals(
            SharedCopyCheck.Version(SharedCopyCheck.versionOf(size = 500, end = copy)),
            source { respondEnd(copy, 500) }.checkSharedCopy(LINK, endSize = 900),
        )
    }

    @Test
    fun `only a copy the service has no more is gone`() = runTest {
        listOf(HttpStatusCode.NotFound, HttpStatusCode.Forbidden, HttpStatusCode.Gone).forEach { status ->
            assertEquals(SharedCopyCheck.Gone, source { respondError(status) }.checkSharedCopy(LINK, endSize = 100), "$status")
        }
        listOf(HttpStatusCode.TooManyRequests, HttpStatusCode.BadGateway, HttpStatusCode.BadRequest, HttpStatusCode.Unauthorized).forEach { status ->
            assertEquals(SharedCopyCheck.Unreachable, source { respondError(status) }.checkSharedCopy(LINK, endSize = 100), "$status")
        }
        assertEquals(SharedCopyCheck.Unreachable, source { throw IllegalStateException("No route to host") }.checkSharedCopy(LINK, endSize = 100))
    }

    @Test
    fun `a whole page or a cut off end says nothing about the copy`() = runTest {
        assertEquals(SharedCopyCheck.Unreachable, source { respond("<html>Sign in to this network</html>") }.checkSharedCopy(LINK, endSize = 100))
        assertEquals(
            SharedCopyCheck.Unreachable,
            source { respond(ByteArray(40), HttpStatusCode.PartialContent, headersOf(HttpHeaders.ContentRange, "bytes 400-499/500")) }.checkSharedCopy(LINK, endSize = 100),
        )
    }

    private fun MockRequestHandleScope.respondEnd(copy: ByteArray, length: Int) = respond(
        copy.copyOfRange(copy.size - length, copy.size),
        HttpStatusCode.PartialContent,
        headersOf(HttpHeaders.ContentRange, "bytes ${copy.size - length}-${copy.size - 1}/${copy.size}"),
    )

    private fun TestScope.source(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = ImportDownloadRemoteSourceImpl(
        httpClientHolder = HttpClientHolder(dispatcher = StandardTestDispatcher(testScheduler)) {
            HttpClient(MockEngine.create {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler(handler)
            }) { configureClient(userAgent = null, hasSocketTimeout = false) }
        },
    )

    private companion object {
        val LINK = checkNotNull(
            ShareLinks.create(
                provider = SyncProviderId.DROPBOX,
                kind = SharedLinkKind.SETLIST,
                shareId = "k3jq7abcdz2m5x6y",
                parts = listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"),
                title = "Gig",
            ),
        )
    }
}
