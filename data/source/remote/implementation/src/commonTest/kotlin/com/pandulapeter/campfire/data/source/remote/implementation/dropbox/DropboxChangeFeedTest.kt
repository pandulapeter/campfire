/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteChanges
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import com.pandulapeter.campfire.data.source.remote.implementation.network.configureClient
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.utils.io.ClosedReadChannelException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How the provider watches the app folder: the listing's cursor, the long poll on it, and the changes since it. */
class DropboxChangeFeedTest {

    private val dropbox = FakeDropbox()

    @Test
    fun `a listing names the cursor of its last page`() = runTest {
        dropbox.pageSize = 1
        listOf("/songs/a.cho", "/songs/b.cho").forEach { dropbox.write(it, byteArrayOf(1)) }
        val provider = providerOf(dropbox)

        assertTrue(provider.changesSince(provider.list().cursor!!).files.isEmpty())
    }

    @Test
    fun `a listing names the revision of each document at the top of the folder`() = runTest {
        dropbox.pageSize = 2
        val preferences = dropbox.write("/preferences.json", byteArrayOf(1))
        dropbox.write("/songs/a.cho", byteArrayOf(1))

        val listing = providerOf(dropbox).list()

        assertEquals(mapOf("preferences.json" to preferences.revision), listing.documentRevisions)
        assertEquals(listOf("a.cho"), listing.files.map { it.name })
    }

    /** Costing a download, rather than being taken for the revision an index without one names. */
    @Test
    fun `a document listed without a revision is left out of the revisions`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"entries":[{".tag":"file","name":"notes.txt","path_lower":"/notes.txt"}],"cursor":"1","has_more":false}""")
        }

        assertTrue(provider.list().documentRevisions.isEmpty())
    }

    @Test
    fun `a wait ends with the first change after its cursor and without one says so`() = runTest {
        val provider = providerOf(dropbox)
        val cursor = provider.list().cursor!!
        assertFalse(provider.awaitChanges(cursor))

        val waitedFrom = currentTime
        launch {
            delay(10_000)
            dropbox.write("/songs/a.cho", byteArrayOf(1))
        }
        assertTrue(provider.awaitChanges(cursor))
        assertEquals(10_000, currentTime - waitedFrom)
        assertEquals(listOf("a.cho"), provider.changesSince(cursor).files.map { it.name })
    }

    @Test
    fun `a cursor Dropbox no longer takes is answered as a change`() = runTest {
        val provider = providerOf(dropbox)
        val cursor = provider.list().cursor!!
        dropbox.expireCursors()

        assertTrue(provider.awaitChanges(cursor))
    }

    @Test
    fun `the changes since a cursor follow its pages and are sorted into files and deletions and documents`() = runTest {
        listOf("/songs/gone.cho", "/songs/sub/x.cho", "/setlists/summer.setlist.json").forEach { dropbox.write(it, byteArrayOf(1)) }
        dropbox.tellsFoldersWhole = true
        val provider = providerOf(dropbox)
        val cursor = provider.list().cursor!!
        dropbox.pageSize = 2
        val song = dropbox.write("/songs/Wonderwall.cho", byteArrayOf(1))
        listOf("/songs/gone.cho", "/songs/sub/x.cho", "/setlists").forEach(dropbox::delete)
        listOf("/preferences.json", "/notes/notes.txt").forEach { dropbox.write(it, byteArrayOf(1)) }

        val changes = provider.changesSince(cursor)

        assertEquals(
            expected = RemoteChanges(
                files = listOf(RemoteFile(LibraryCollections.SONGS, name = "Wonderwall.cho", revision = song.revision!!, contentHash = song.contentHash, size = 1)),
                deletedFiles = listOf(RemoteChanges.DeletedFile(LibraryCollections.SONGS, name = "gone.cho")),
                documents = setOf("preferences.json", "setlists"),
                cursor = changes.cursor,
            ),
            actual = changes,
        )
        assertTrue(provider.changesSince(changes.cursor).files.isEmpty())
    }

    @Test
    fun `a listing without a cursor names none`() = runTest {
        val provider = dropboxProvider { respondJson(EMPTY_LISTING) }

        assertNull(provider.list().cursor)
    }

    @Test
    fun `waiting for changes sends the cursor without a token and answers what Dropbox says`() = runTest {
        var url = ""
        var body: JsonObject? = null
        var authorization: String? = "unread"
        val provider = dropboxProvider(configure = { install(HttpTimeout) }) { request ->
            url = request.url.toString()
            body = Json.parseToJsonElement((request.body as TextContent).text) as JsonObject
            authorization = request.headers["Authorization"]
            respondJson("""{"changes":true}""")
        }

        assertTrue(provider.awaitChanges("cursor 1"))
        assertEquals("https://notify.dropboxapi.com/2/files/list_folder/longpoll", url)
        assertEquals(JsonPrimitive("cursor 1"), body?.get("cursor"))
        assertNull(authorization)
    }

    @Test
    fun `a wait cut off without an answer is the network failing and is sent once`() = runTest {
        var requests = 0
        val provider = dropboxProvider(configure = { install(HttpTimeout) }) {
            requests++
            throw ClosedReadChannelException()
        }

        assertFailsWith<SyncNetworkException> { provider.awaitChanges("cursor 1") }
        assertEquals(1, requests)
    }

    @Test
    fun `a stalled wait fails within the call’s own bound`() = runTest {
        var requests = 0
        val provider = dropboxProvider(
            configure = { configureClient(userAgent = null, hasSocketTimeout = false) },
            engineDispatcher = StandardTestDispatcher(testScheduler),
        ) {
            requests++
            awaitCancellation()
        }

        assertFailsWith<SyncNetworkException> { provider.awaitChanges("cursor 1") }
        assertEquals(1, requests)
        assertTrue(currentTime <= DropboxChangeFeed.LONGPOLL_CALL_TIMEOUT_MILLIS + 1_000, "The wait took $currentTime ms to fail.")
    }

    @Test
    fun `a wait Dropbox asks for is waited before answering`() = runTest {
        val provider = dropboxProvider(configure = { install(HttpTimeout) }) { respondJson("""{"changes":false,"backoff":30}""") }

        provider.awaitChanges("cursor 1")

        assertTrue(currentTime >= 30_000)
    }

    @Test
    fun `a change reported with a wait Dropbox asks for is answered at once and the next poll waits`() = runTest {
        var polls = 0
        val provider = dropboxProvider(configure = { install(HttpTimeout) }) {
            polls++
            respondJson(if (polls == 1) """{"changes":true,"backoff":30}""" else """{"changes":false}""")
        }

        assertTrue(provider.awaitChanges("cursor 1"))
        assertEquals(0L, currentTime)

        provider.awaitChanges("cursor 2")

        assertTrue(currentTime >= 30_000)
        assertEquals(2, polls)
    }

    @Test
    fun `a long poll is sent while a rate limit holds back the other calls`() = runTest {
        var polledAt: Long? = null
        val provider = dropboxProvider(engineDispatcher = StandardTestDispatcher(testScheduler)) { request ->
            if (request.url.toString() == DropboxChangeFeed.LONGPOLL_URL) {
                polledAt = currentTime
                respondJson("""{"changes":true}""")
            } else {
                respond(content = "", status = HttpStatusCode.TooManyRequests, headers = headersOf(HttpHeaders.RetryAfter, "30"))
            }
        }
        val listing = launch { val _ = runCatching { provider.list() } }
        runCurrent()
        assertTrue(provider.awaitChanges("cursor 1"))
        assertEquals(expected = 0L, actual = polledAt)
        listing.cancel()
    }
}
