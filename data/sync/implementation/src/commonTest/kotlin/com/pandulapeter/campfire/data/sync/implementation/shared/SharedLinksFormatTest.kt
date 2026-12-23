/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SharedLinksFormatTest {

    @Test
    fun `an edit keeps the members a later version added - at the top and in each entry`() {
        val text = """
            { "version": 1, "owner": "later", "links": [ {
                "shareId": "aaaaaaaaaaaaaaaa", "kind": "song", "fileName": "a.cho", "title": "A", "fileId": "f",
                "rlkey": "k", "sharedAt": "2026-10-16", "state": "ok", "colour": "red"
            } ] }
        """.trimIndent()
        val document = readable(text)

        val edited = Json.parseToJsonElement(SharedLinksFormat.encode(document.copy(links = document.links.map { it.copy(title = "B") })))

        assertEquals(JsonPrimitive("later"), edited.jsonObject["owner"])
        val entry = edited.jsonObject.getValue("links").jsonArray.single().jsonObject
        assertEquals(JsonPrimitive("red"), entry["colour"])
        assertEquals(JsonPrimitive("B"), entry["title"])
    }

    @Test
    fun `the stopped shares are written only where there are any and read back`() {
        val document = SharedLinksDocument(stopped = listOf("aaaaaaaaaaaaaaaa"))

        assertEquals(document, readable(SharedLinksFormat.encode(document)))
        assertFalse("stopped" in Json.parseToJsonElement(SharedLinksFormat.encode(SharedLinksDocument())).jsonObject)
    }

    @Test
    fun `stopped shares read as the ids among them and none where they are no list`() {
        assertEquals(emptyList<String>(), readable("""{ "version": 1, "links": [], "stopped": "aaaaaaaaaaaaaaaa" }""").stopped)
        assertEquals(listOf("b"), readable("""{ "version": 1, "links": [], "stopped": [ 1, "b" ] }""").stopped)
    }

    @Test
    fun `a list notes the shares an edit takes out of it and keeps the newest of them`() {
        val before = SharedLinksDocument(links = listOf("a", "b", "c").map { SharedLinksEntry(shareId = it) }, stopped = List(SharedLinksDocument.MAX_STOPPED) { "old$it" })

        val after = before.copy(links = before.links.drop(2)).withStopsSince(before)

        assertEquals(listOf("a", "b"), after.stopped.takeLast(2))
        assertEquals(SharedLinksDocument.MAX_STOPPED, after.stopped.size)
        assertEquals("old2", after.stopped.first())
    }

    @Test
    fun `what is written reads back the same`() {
        val document = SharedLinksDocument(
            links = listOf(
                SharedLinksEntry(
                    shareId = "aaaaaaaaaaaaaaaa",
                    kind = "setlist",
                    fileName = "gig.setlist.json",
                    title = "Gig",
                    fileId = "f",
                    rlkey = "k",
                    state = SharedLinksEntry.STATE_TOO_LARGE,
                    built = SharedCopyBuild(inputs = "i", build = 412),
                ),
            ),
        )

        assertEquals(document, readable(SharedLinksFormat.encode(document)))
    }

    @Test
    fun `a Google Drive entry names its service and reads back as a version 2 link`() {
        val entry = SharedLinksEntry(
            shareId = "aaaaaaaaaaaaaaaa",
            kind = "song",
            fileName = "a.cho",
            title = "A",
            provider = SyncProviderId.GOOGLE_DRIVE.id,
            parts = listOf(DRIVE_FILE_ID),
        )

        val written = Json.parseToJsonElement(SharedLinksFormat.encode(SharedLinksDocument(links = listOf(entry))))
        val read = readable(written.toString()).links.single()

        assertEquals(entry, read)
        assertTrue(read.unknownFields.isEmpty())
        assertEquals(SyncProviderId.GOOGLE_DRIVE, read.toShare()?.link?.provider)
        assertEquals("2.gdrive.song.aaaaaaaaaaaaaaaa.$DRIVE_FILE_ID.A", read.toShare()?.link?.payload)
    }

    @Test
    fun `a Dropbox entry is written without a service or parts of its own`() {
        val entry = SharedLinksEntry(shareId = "aaaaaaaaaaaaaaaa", kind = "song", fileName = "a.cho", title = "A", fileId = "f", rlkey = "k")

        val written = Json.parseToJsonElement(SharedLinksFormat.encode(SharedLinksDocument(links = listOf(entry))))
            .jsonObject.getValue("links").jsonArray.single().jsonObject

        assertFalse("provider" in written)
        assertFalse("parts" in written)
        assertEquals(listOf("f", "k"), readable("""{"links": [$written]}""").links.single().linkParts)
    }

    @Test
    fun `an entry of a service this version does not know is kept but shown as no share`() {
        val document = readable("""{"links": [ {"shareId": "aaaaaaaaaaaaaaaa", "kind": "song", "provider": "onedrive", "parts": ["x"]} ]}""")

        assertEquals(listOf("aaaaaaaaaaaaaaaa"), document.links.map { it.shareId })
        assertTrue(document.toShares().isEmpty())
    }

    @Test
    fun `a copy marked missing reads back as such - beside a member a later version added`() {
        val text = """
            { "links": [ {
                "shareId": "aaaaaaaaaaaaaaaa", "kind": "song", "fileName": "a.cho", "title": "A", "fileId": "f",
                "rlkey": "k", "state": "orphaned", "copyMissing": true, "colour": "red"
            } ] }
        """.trimIndent()

        val entry = readable(SharedLinksFormat.encode(readable(text))).links.single()

        assertTrue(entry.copyMissing)
        assertEquals(mapOf("colour" to JsonPrimitive("red")), entry.unknownFields)
        assertEquals(ShareState.COPY_MISSING, entry.toShare()?.state)
    }

    @Test
    fun `an entry leaving its drawings out says so and one including them is written without the member`() {
        val entry = SharedLinksEntry(shareId = "aaaaaaaaaaaaaaaa", kind = "song", fileName = "a.cho", title = "A", fileId = "f", rlkey = "k")

        val without = readable(SharedLinksFormat.encode(SharedLinksDocument(links = listOf(entry.copy(includesDrawings = false))))).links.single()
        val written = SharedLinksFormat.encode(SharedLinksDocument(links = listOf(without.copy(includesDrawings = null))))

        assertFalse(without.areDrawingsIncluded)
        assertEquals(false, without.toShare()?.includesDrawings)
        assertTrue(without.unknownFields.isEmpty())
        assertFalse("includesDrawings" in written)
        assertEquals(true, readable(written).links.single().toShare()?.includesDrawings)
    }

    @Test
    fun `an entry written before copies were marked missing has its copy`() {
        val entry = readable("""{"links": [ {"shareId": "aaaaaaaaaaaaaaaa", "state": "orphaned"} ]}""").links.single()

        assertFalse(entry.copyMissing)
    }

    @Test
    fun `a later version’s list is told apart from one that cannot be read`() {
        assertEquals(SharedLinksFormat.Decoded.FromNewerVersion(2), SharedLinksFormat.decode("""{"version": 2}"""))
        assertEquals(SharedLinksFormat.Decoded.Unreadable, SharedLinksFormat.decode("""{"version": "one"}"""))
        assertEquals(SharedLinksFormat.Decoded.Unreadable, SharedLinksFormat.decode("""[1, 2]"""))
        assertEquals(SharedLinksFormat.Decoded.Unreadable, SharedLinksFormat.decode("""{"links": {}}"""))
    }

    @Test
    fun `an entry without a share id is dropped and the rest are read`() {
        val document = readable("""{"links": [ {"title": "No id"}, 5, {"shareId": "aaaaaaaaaaaaaaaa"} ]}""")

        assertEquals(listOf("aaaaaaaaaaaaaaaa"), document.links.map { it.shareId })
    }

    @Test
    fun `the shares are the readable entries - most recently shared first`() {
        fun entry(shareId: String, sharedAt: String?, state: String = SharedLinksEntry.STATE_OK) = SharedLinksEntry(
            shareId = shareId,
            kind = "song",
            fileName = "$shareId.cho",
            title = shareId,
            fileId = "f",
            rlkey = "k",
            sharedAt = sharedAt,
            state = state,
        )
        val document = SharedLinksDocument(
            links = listOf(
                entry("aaaaaaaaaaaaaaaa", "2026-10-01"),
                entry("bbbbbbbbbbbbbbbb", null),
                entry("cccccccccccccccc", "2026-10-02", SharedLinksEntry.STATE_ORPHANED),
                entry("dddddddddddddddd", "2026-10-01", "unknown"),
                entry("not a share id!!", "2026-10-03"),
            ),
        )

        val shares = document.toShares()

        assertEquals(listOf("cccccccccccccccc", "dddddddddddddddd", "aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb"), shares.map { it.shareId })
        assertEquals(listOf(ShareState.ORPHANED, ShareState.OK, ShareState.OK, ShareState.OK), shares.map { it.state })
        assertEquals(LocalDate(2026, 10, 2), shares.first().sharedAt)
    }

    @Test
    fun `a registry nested past the bound is unreadable rather than overflowing the stack`() = assertEquals(
        SharedLinksFormat.Decoded.Unreadable,
        SharedLinksFormat.decode("""{"version":1,"links":[],"x":""" + "[".repeat(100_000) + "]".repeat(100_000) + "}"),
    )

    @Test
    fun `a registry past the token budget is unreadable rather than parsed`() = assertEquals(
        SharedLinksFormat.Decoded.Unreadable,
        SharedLinksFormat.decode("""{"version":1,"links":[],"x":[""" + List(600_001) { "0" }.joinToString(",") + "]}"),
    )

    private fun readable(text: String) = assertIs<SharedLinksFormat.Decoded.Readable>(SharedLinksFormat.decode(text)).document

    private companion object {
        const val DRIVE_FILE_ID = "1aBcD_eFgHiJkLmNoPqRsTuVwXyZ-0123"
    }
}
