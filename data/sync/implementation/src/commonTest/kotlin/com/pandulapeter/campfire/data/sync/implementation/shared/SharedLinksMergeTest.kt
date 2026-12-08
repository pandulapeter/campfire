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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SharedLinksMergeTest {

    @Test
    fun `every entry of either list is kept and the kept list’s entry stands for an id in both`() {
        val kept = SharedLinksDocument(links = listOf(entry("a", title = "kept"), entry("b")))
        val other = SharedLinksDocument(links = listOf(entry("a", title = "other"), entry("c")))

        val merged = merged(kept, other)

        assertEquals(listOf("a" to "kept", "b" to "b", "c" to "c"), merged.links.map { it.shareId to it.title })
    }

    @Test
    fun `a share either list stopped is in neither`() {
        val kept = SharedLinksDocument(links = listOf(entry("a"), entry("b")), stopped = listOf("c"))
        val other = SharedLinksDocument(links = listOf(entry("a"), entry("c")), stopped = listOf("b"))

        val merged = merged(kept, other)

        assertEquals(listOf("a"), merged.links.map { it.shareId })
        assertEquals(listOf("c", "b"), merged.stopped)
    }

    @Test
    fun `a copy either list found missing stays missing`() {
        val kept = SharedLinksDocument(links = listOf(entry("a")))
        val other = SharedLinksDocument(links = listOf(entry("a").copy(state = SharedLinksEntry.STATE_ORPHANED, copyMissing = true)))

        val entry = merged(kept, other).links.single()

        assertEquals(true, entry.copyMissing)
        assertEquals(SharedLinksEntry.STATE_ORPHANED, entry.state)
    }

    @Test
    fun `a list holding all of the other one needs no merge`() {
        val kept = SharedLinksDocument(links = listOf(entry("a"), entry("b")), stopped = listOf("c"))
        val other = SharedLinksDocument(links = listOf(entry("b", title = "older title")), stopped = listOf("c"))

        assertNull(SharedLinksMerge.merge(encoded(kept), encoded(other)))
    }

    @Test
    fun `a list that cannot be read or is a later version’s is not merged`() {
        val list = encoded(SharedLinksDocument(links = listOf(entry("a"))))

        assertNull(SharedLinksMerge.merge(list, "not json".encodeToByteArray()))
        assertNull(SharedLinksMerge.merge("""{ "version": 2, "links": [] }""".encodeToByteArray(), list))
    }

    private fun merged(kept: SharedLinksDocument, other: SharedLinksDocument) = assertIs<SharedLinksFormat.Decoded.Readable>(
        SharedLinksFormat.decode(SharedLinksMerge.merge(encoded(kept), encoded(other))!!.decodeToString()),
    ).document

    private fun encoded(document: SharedLinksDocument) = SharedLinksFormat.encode(document).encodeToByteArray()

    private fun entry(shareId: String, title: String = shareId) = SharedLinksEntry(shareId = shareId, kind = "song", fileName = "$shareId.cho", title = title)
}
