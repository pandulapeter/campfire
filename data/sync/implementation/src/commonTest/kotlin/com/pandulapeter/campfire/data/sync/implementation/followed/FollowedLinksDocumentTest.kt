/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.followed

import com.pandulapeter.campfire.data.model.follow.FollowedName
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class FollowedLinksDocumentTest {

    @Test
    fun `a list is read back as it was written`() {
        val document = FollowedLinksDocument(entries = listOf(FIRST_LINK, SECOND_LINK).map(FollowedLinksDocument.Entry::of))

        assertEquals(document, read(document.encode()))
        assertEquals(listOf(FIRST_LINK, SECOND_LINK).map(FollowedName::keyOf).toSet(), document.keys)
    }

    @Test
    fun `what a later version wrote stays through an edit`() {
        val document = read("""{"version": 1, "note": "x", "links": [{"link": "https://campfire-songbook.com/s/#99.new", "color": "red"}]}""")

        assertEquals(emptySet(), document.keys)
        val written = document.copy(entries = document.entries + FollowedLinksDocument.Entry.of(FIRST_LINK)).encode()
        listOf("note", "99.new", "red").forEach { assertContains(written, it) }
    }

    @Test
    fun `a list of a later version and one that is no list are told apart`() {
        assertEquals(FollowedLinksDocument.Decoded.FromNewerVersion, FollowedLinksDocument.decode("""{"version": 2, "links": {}}"""))
        listOf("", "[]", "{}", """{"version": 1}""", "[".repeat(100_000)).forEach {
            assertEquals(FollowedLinksDocument.Decoded.Unreadable, FollowedLinksDocument.decode(it))
        }
    }

    @Test
    fun `two lists in one folder become one with every link of either`() {
        val first = listOf(FIRST_LINK).document().encode().encodeToByteArray()
        val both = listOf(SECOND_LINK, FIRST_LINK).document().encode().encodeToByteArray()

        val merged = checkNotNull(FollowedLinksDocument.Merge.merge(kept = first, other = both))
        assertEquals(listOf(FIRST_LINK, SECOND_LINK).document(), read(merged.decodeToString()))
        assertNull(FollowedLinksDocument.Merge.merge(kept = both, other = first))
    }

    private fun read(text: String) = assertIs<FollowedLinksDocument.Decoded.Readable>(FollowedLinksDocument.decode(text)).document
}
