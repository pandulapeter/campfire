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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncDocumentTooLargeException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * What a listing, an upload, and a download come to in a Dropbox folder ([FakeDropbox]), and how answers that are not
 * Dropbox's own, or cut short, are read.
 */
class DropboxFilesTest {

    private val dropbox = FakeDropbox()

    @Test
    fun `a listing follows its cursor and reports only the files of the library folders`() = runTest {
        dropbox.pageSize = 2
        val song = dropbox.write("/songs/Wonderwall.cho", "Wonderwall".encodeToByteArray())
        val setlist = dropbox.write("/setlists/summer.setlist.json", "{}".encodeToByteArray())
        listOf("/songs/gone.cho", "/preferences.json", "/songs/sub/x.cho", "/notes/notes.txt").forEach { dropbox.write(it, byteArrayOf(1)) }
        dropbox.delete("/songs/gone.cho")

        assertEquals(
            expected = setOf(
                RemoteFile(LibraryCollections.SONGS, name = "Wonderwall.cho", revision = song.revision!!, contentHash = song.contentHash, size = 10),
                RemoteFile(LibraryCollections.SETLISTS, name = "summer.setlist.json", revision = setlist.revision!!, contentHash = setlist.contentHash, size = 2),
            ),
            actual = providerOf(dropbox).list().files.toSet(),
        )
    }

    @Test
    fun `a file deleted while the pages of a listing are read is not listed`() = runTest {
        dropbox.pageSize = 1
        dropbox.tellsFoldersWhole = true
        listOf("/songs/a.cho", "/songs/b.cho", "/setlists/summer.setlist.json", "/index.json", "/notes.txt").forEach { dropbox.write(it, byteArrayOf(1)) }
        // Once every entry but the last was listed, one a page, the two folders among them.
        dropbox.beforeRequest = { if (dropbox.requests.size == 6) listOf("/songs/a.cho", "/setlists", "/index.json").forEach(dropbox::delete) }

        val listing = providerOf(dropbox).list()

        assertEquals(listOf("b.cho"), listing.files.map { it.name })
        assertEquals(setOf("notes.txt"), listing.documentRevisions.keys)
    }

    @Test
    fun `an upload replaces the revision it expects and a new file nothing`() = runTest {
        val provider = providerOf(dropbox)

        val added = assertIs<RemoteWriteResult.Written>(provider.upload(LibraryCollections.SONGS, "Café.cho", ORIGINAL, expectedRevision = null))
        val updated = assertIs<RemoteWriteResult.Written>(provider.upload(LibraryCollections.SONGS, "Café.cho", EDITED, expectedRevision = added.revision))

        assertEquals(listOf("/songs/Café.cho" to updated.revision), dropbox.files().map { it.path to it.revision })
        assertContentEquals(EDITED, dropbox.entry("/songs/Café.cho")?.bytes)
    }

    @Test
    fun `an upload the file moved under is a conflict rather than a failure`() = runTest {
        val provider = providerOf(dropbox)
        val listed = dropbox.write("/songs/song.cho", ORIGINAL)
        dropbox.write("/songs/song.cho", EDITED)

        assertEquals(RemoteWriteResult.Conflict, provider.upload(LibraryCollections.SONGS, "song.cho", byteArrayOf(1), expectedRevision = listed.revision))
        assertEquals(RemoteWriteResult.Conflict, provider.upload(LibraryCollections.SONGS, "song.cho", byteArrayOf(1), expectedRevision = null))
        assertContentEquals(EDITED, dropbox.entry("/songs/song.cho")?.bytes)
    }

    /** Dropbox answers bytes it already has with the file as it is, so a write sent again is never its own conflict. */
    @Test
    fun `an upload whose answer was lost is sent again and answered with the revision it wrote`() = runTest {
        var isLost = false
        dropbox.landsThenTimesOut = { !isLost.also { isLost = true } }

        val written = assertIs<RemoteWriteResult.Written>(providerOf(dropbox).upload(LibraryCollections.SONGS, "song.cho", ORIGINAL, expectedRevision = null))

        assertEquals(listOf(written.revision), dropbox.revisionsOf("/songs/song.cho").map { it.revision })
        assertEquals(2, dropbox.requests.size)
    }

    @Test
    fun `an upload under another case of the name renames the file`() = runTest {
        val listed = dropbox.write("/songs/Hallelujah.cho", ORIGINAL)

        assertIs<RemoteWriteResult.Written>(providerOf(dropbox).upload(LibraryCollections.SONGS, "hallelujah.cho", EDITED, expectedRevision = listed.revision))

        assertEquals(listOf("/songs/hallelujah.cho"), dropbox.files().map { it.path })
    }

    @Test
    fun `a download answers the bytes and the revision it fetched`() = runTest {
        val file = dropbox.write("/songs/song.cho", ORIGINAL)
        val downloaded = providerOf(dropbox).download(LibraryCollections.SONGS, "song.cho", maxSize = SONG_LIMIT)
        assertContentEquals(ORIGINAL, downloaded.bytes)
        assertEquals(file.revision, downloaded.revision)
    }

    @Test
    fun `a document that is not there is no document rather than a failure`() = runTest {
        val provider = providerOf(dropbox)
        assertNull(provider.downloadDocument("preferences.json"))
        dropbox.write("/preferences.json", ORIGINAL)
        assertContentEquals(ORIGINAL, provider.downloadDocument("preferences.json")?.bytes)
    }

    @Test
    fun `a deletion a later listing page names without a path removes nothing`() = runTest {
        var pages = 0
        val provider = dropboxProvider {
            pages++
            if (pages == 1) {
                respondJson(
                    """{"entries":[
                        {".tag":"file","name":"a.cho","path_lower":"/songs/a.cho","rev":"r1"}
                    ],"cursor":"next page","has_more":true}""",
                )
            } else {
                respondJson("""{"entries":[{".tag":"deleted","name":"a.cho"}],"cursor":"","has_more":false}""")
            }
        }

        val listing = provider.list()

        assertEquals(listOf("a.cho"), listing.files.map { it.name })
    }

    @Test
    fun `a download that names no revision fails`() = runTest {
        val provider = dropboxProvider { respond(content = "song", status = HttpStatusCode.OK) }
        assertFailsWith<DropboxApiException> { provider.download(LibraryCollections.SONGS, "song.cho", maxSize = SONG_LIMIT) }
    }

    /** An empty object from something in between would otherwise read as an empty folder, and every song as deleted. */
    @Test
    fun `a listing answered with an empty object is the network failing`() = runTest {
        for (answer in listOf("{}", """{"error":"blocked"}""")) {
            val provider = dropboxProvider { respondJson(answer) }
            assertFailsWith<SyncNetworkException>(answer) { provider.list() }
        }
    }

    @Test
    fun `a listing page with more to come but no cursor is the network failing`() = runTest {
        val provider = dropboxProvider { respondJson("""{"entries":[],"cursor":"","has_more":true}""") }
        assertFailsWith<SyncNetworkException> { provider.list() }
    }

    @Test
    fun `an upload receipt without a revision is the network failing`() = runTest {
        for (receipt in listOf("""{"name":"song.cho"}""", """{"rev":""}""")) {
            val provider = dropboxProvider { respondJson(receipt) }
            assertFailsWith<SyncNetworkException>(receipt) { provider.upload(LibraryCollections.SONGS, "song.cho", ByteArray(1), null) }
        }
    }

    /** A body cut short without a declared length would otherwise be written as the song and indexed as in step. */
    @Test
    fun `a download shorter than the file Dropbox describes fails`() = runTest {
        val provider = dropboxProvider { downloadAnswer("""{"rev":"r7","size":4000}""") }
        assertFailsWith<DropboxApiException> { provider.download(LibraryCollections.SONGS, "song.cho", maxSize = SONG_LIMIT) }
    }

    @Test
    fun `a download whose bytes do not hash to Dropbox’s hash fails`() = runTest {
        val hash = dropboxContentHash("sing".encodeToByteArray())
        val provider = dropboxProvider { downloadAnswer("""{"rev":"r7","size":4,"content_hash":"$hash"}""") }
        assertFailsWith<DropboxApiException> { provider.download(LibraryCollections.SONGS, "song.cho", maxSize = SONG_LIMIT) }
    }

    @Test
    fun `a document shorter than the file Dropbox describes fails`() = runTest {
        val provider = dropboxProvider { downloadAnswer("""{"rev":"r7","size":4000}""") }
        assertFailsWith<DropboxApiException> { provider.downloadDocument("preferences.json") }
    }

    @Test
    fun `a document Dropbox describes as larger than the limit is refused with its revision without reading its body`() = runTest {
        var requests = 0
        val provider = dropboxProvider {
            requests++
            respond(
                content = unreadableBody(),
                status = HttpStatusCode.OK,
                headers = headersOf("Dropbox-API-Result", """{"rev":"r1","size":${MAXIMUM_DOCUMENT_SIZE + 1}}"""),
            )
        }

        val refusal = assertFailsWith<SyncDocumentTooLargeException> { provider.downloadDocument("preferences.json") }

        assertEquals("r1", refusal.revision)
        assertEquals(1, requests)
    }

    @Test
    fun `a document whose body runs past the limit without a declared size is refused with its revision`() = runTest {
        var requests = 0
        val provider = dropboxProvider {
            requests++
            respond(content = oversizedBody(), status = HttpStatusCode.OK, headers = headersOf("Dropbox-API-Result", """{"rev":"r1"}"""))
        }

        val refusal = assertFailsWith<SyncDocumentTooLargeException> { provider.downloadDocument("preferences.json") }

        assertEquals("r1", refusal.revision)
        assertEquals(1, requests)
    }

    @Test
    fun `a library file larger than the caller’s limit is one file’s failure - asked once`() = runTest {
        val declared = """{"rev":"r1","size":${SONG_LIMIT + 1}}"""
        val answers = listOf<MockRequestHandleScope.() -> HttpResponseData>(
            { respond(content = unreadableBody(), status = HttpStatusCode.OK, headers = headersOf("Dropbox-API-Result", declared)) },
            { respond(content = ByteArray(SONG_LIMIT.toInt() + 1), status = HttpStatusCode.OK, headers = headersOf("Dropbox-API-Result", """{"rev":"r1"}""")) },
        )
        for (answer in answers) {
            var requests = 0
            val provider = dropboxProvider {
                requests++
                answer()
            }

            assertFailsWith<DropboxApiException> { provider.download(LibraryCollections.SONGS, "song.cho", maxSize = SONG_LIMIT) }
            assertEquals(1, requests)
        }
    }

    @Test
    fun `a library file is held to the caller’s limit rather than the documents’`() = runTest {
        val attachment = oversizedBody()
        val provider = dropboxProvider {
            respond(content = attachment, status = HttpStatusCode.OK, headers = headersOf("Dropbox-API-Result", """{"rev":"r1","size":${attachment.size}}"""))
        }

        val downloaded = provider.download(LibraryCollections.FILES, "3fa9c2e81b7d4f06.pdf", maxSize = attachment.size.toLong())

        assertEquals(attachment.size, downloaded.bytes.size)
    }

    private fun JsonElement.field(name: String) = (this as JsonObject)[name]

    /** A download of the body `song`, described by [metadata] as Dropbox's `Dropbox-API-Result` header. */
    private fun MockRequestHandleScope.downloadAnswer(metadata: String) =
        respond(content = "song", status = HttpStatusCode.OK, headers = headersOf("Dropbox-API-Result", metadata))

    /** A body one byte past the limit of a folder document. */
    private fun oversizedBody() = ByteArray(MAXIMUM_DOCUMENT_SIZE.toInt() + 1)

    /** A body that fails the moment anything reads it, so a refusal that reads it is retried and ends as a network failure. */
    private fun unreadableBody(): ByteReadChannel = ByteChannel().apply { cancel(IllegalStateException("The body was read.")) }

    private companion object {
        val ORIGINAL = "Original".encodeToByteArray()
        val EDITED = "Edited".encodeToByteArray()

        /** A library file's limit small enough for a test to pass it. */
        const val SONG_LIMIT = 1024L
    }
}
