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
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.sync.model.SharedLinkResult
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The shared copies: where they are written, how their links are made, and where the listing reports them. */
class DropboxSharingTest {

    private val dropbox = FakeDropbox()

    @Test
    fun `a shared copy is written under its id in the shared folder with the rules of any upload`() = runTest {
        val provider = providerOf(dropbox)

        val written = assertIs<RemoteWriteResult.Written>(provider.uploadSharedFile(SHARE_ID, byteArrayOf(1), expectedRevision = null))
        dropbox.write(SHARED_PATH, byteArrayOf(2))

        assertEquals(RemoteWriteResult.Conflict, provider.uploadSharedFile(SHARE_ID, byteArrayOf(3), expectedRevision = written.revision))
        assertEquals(listOf(SHARED_PATH), dropbox.files().map { it.path })
    }

    @Test
    fun `a copy that has a link already keeps the one it has until it is deleted`() = runTest {
        val provider = providerOf(dropbox)
        dropbox.write(SHARED_PATH, byteArrayOf(1))
        val created = provider.createSharedLink(SHARE_ID)
        dropbox.write(SHARED_PATH, byteArrayOf(2))

        assertIs<SharedLinkResult.Created>(created)
        assertEquals(created, provider.createSharedLink(SHARE_ID))

        dropbox.delete(SHARED_PATH)
        dropbox.write(SHARED_PATH, byteArrayOf(2))
        assertNotEquals(created, provider.createSharedLink(SHARE_ID))
    }

    @Test
    fun `a copy is there until it is deleted and deleting it again is success`() = runTest {
        val provider = providerOf(dropbox)
        dropbox.write(SHARED_PATH, byteArrayOf(1))
        assertTrue(provider.hasSharedFile(SHARE_ID, linkParts = emptyList()))

        provider.deleteSharedFile(SHARE_ID, linkParts = emptyList())
        provider.deleteSharedFile(SHARE_ID, linkParts = emptyList())

        assertFalse(provider.hasSharedFile(SHARE_ID, linkParts = emptyList()))
    }

    /**
     * Neither the library's pass nor its deletion guard may ever see a shared copy as a song, and a rebuilt copy says
     * nothing another device needs to act on.
     */
    @Test
    fun `a listing reports the shared copies apart from the library files and the change feed never does`() = runTest {
        val provider = providerOf(dropbox)
        val cursor = provider.list().cursor!!
        val copy = dropbox.write(SHARED_PATH, byteArrayOf(1))
        listOf("/shared/notes.txt", "/shared/x/deep.zip").forEach { dropbox.write(it, byteArrayOf(1)) }

        val changes = provider.changesSince(cursor)
        assertTrue(changes.files.isEmpty() && changes.deletedFiles.isEmpty() && changes.documents.isEmpty())

        dropbox.write("/songs/song.cho", byteArrayOf(1))
        val registry = dropbox.write("/shared-links.json", byteArrayOf(1))
        val listing = provider.list()
        assertEquals(listOf(RemoteSharedFile(shareId = SHARE_ID, revision = copy.revision!!, contentHash = copy.contentHash, size = 1)), listing.sharedFiles)
        assertEquals(listOf(LibraryCollections.SONGS), listing.files.map { it.kind })
        assertEquals(mapOf("shared-links.json" to registry.revision), listing.documentRevisions)
    }

    @Test
    fun `a full Dropbox refuses a shared copy as it refuses a song`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"error_summary":"path/insufficient_space/..","error":{}}""", HttpStatusCode.Conflict)
        }
        assertFailsWith<SyncRemoteStorageFullException> { provider.uploadSharedFile(SHARE_ID, byteArrayOf(1), expectedRevision = null) }
    }

    /** It comes from a registry anyone can edit by hand, and must never address a library file. */
    @Test
    fun `a share id that is not a plain name is refused before any request`() = runTest {
        val provider = dropboxProvider { error("No request was expected.") }
        assertFailsWith<IllegalArgumentException> { provider.uploadSharedFile("../songs/song", byteArrayOf(1), expectedRevision = null) }
        assertFailsWith<IllegalArgumentException> { provider.createSharedLink("") }
        assertFailsWith<IllegalArgumentException> { provider.deleteSharedFile("a/b", linkParts = emptyList()) }
    }

    @Test
    fun `a link is asked for public and view only and is read into its parts`() = runTest {
        var body: JsonElement? = null
        val provider = dropboxProvider { request ->
            body = Json.parseToJsonElement((request.body as TextContent).text)
            respondLink(visibility = "public")
        }

        assertEquals(SharedLinkResult.Created(provider = SyncProviderId.DROPBOX, parts = listOf(FILE_ID, RLKEY)), provider.createSharedLink(SHARE_ID))
        assertEquals(JsonPrimitive("/shared/$SHARE_ID.zip"), body?.field("path"))
        val settings = body?.field("settings")
        assertEquals(JsonPrimitive("public"), settings?.field("requested_visibility"))
        assertEquals(JsonPrimitive("public"), settings?.field("audience"))
        assertEquals(JsonPrimitive("viewer"), settings?.field("access"))
    }

    @Test
    fun `a link only the team can open is not public`() = runTest {
        val provider = dropboxProvider { respondLink(visibility = "team_only") }
        assertEquals(SharedLinkResult.NotPublic, provider.createSharedLink(SHARE_ID))
    }

    @Test
    fun `a link whose audience alone is named is judged by it`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"url":"$LINK_URL","link_permissions":{"effective_audience":{".tag":"public"}}}""")
        }
        assertEquals(SharedLinkResult.Created(provider = SyncProviderId.DROPBOX, parts = listOf(FILE_ID, RLKEY)), provider.createSharedLink(SHARE_ID))
    }

    @Test
    fun `an account that may not share is refused`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"error_summary":"settings_error/not_authorized/..","error":{}}""", HttpStatusCode.Conflict)
        }
        assertEquals(SharedLinkResult.Refused, provider.createSharedLink(SHARE_ID))
    }

    @Test
    fun `a public link of an unknown form is refused`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"url":"https://www.dropbox.com/s/abc/x.zip?dl=0","link_permissions":{"resolved_visibility":{".tag":"public"}}}""")
        }
        assertEquals(SharedLinkResult.Refused, provider.createSharedLink(SHARE_ID))
    }

    @Test
    fun `a deletion refused for another reason fails`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"error_summary":"path_write/disallowed_name/..","error":{}}""", HttpStatusCode.Conflict)
        }
        assertFailsWith<DropboxApiException> { provider.deleteSharedFile(SHARE_ID, linkParts = emptyList()) }
    }

    @Test
    fun `a copy that cannot be asked about fails rather than counting as gone`() = runTest {
        val provider = dropboxProvider {
            respondJson("""{"error_summary":"path/restricted_content/..","error":{}}""", HttpStatusCode.Conflict)
        }
        assertFailsWith<DropboxApiException> { provider.hasSharedFile(SHARE_ID, linkParts = emptyList()) }
    }

    private fun MockRequestHandleScope.respondLink(visibility: String) = respondJson(linkJson(visibility))

    private fun linkJson(visibility: String) =
        """{".tag":"file","url":"$LINK_URL","name":"$SHARE_ID.zip","link_permissions":{"resolved_visibility":{".tag":"$visibility"}}}"""

    private fun JsonElement.field(name: String) = (this as JsonObject)[name]

    private companion object {
        const val SHARE_ID = "k3jq2a7bcdefghij"
        const val SHARED_PATH = "/shared/$SHARE_ID.zip"
        const val FILE_ID = "abcdefghij0123456789k"
        const val RLKEY = "abcdefghijklmnopqrstu1234"
        const val LINK_URL = "https://www.dropbox.com/scl/fi/$FILE_ID/$SHARE_ID.zip?rlkey=$RLKEY&dl=0"
    }
}
