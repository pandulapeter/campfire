/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageStatedTitleTest {

    private fun stated(pageTitle: String, vararg songs: Pair<String, String?>) =
        PageTitle.ofStated(songs.map { PageTitle(it.first, it.second) }, pageTitle)?.let { it.title to it.artist }

    @Test
    fun `the stated song the page’s own title names is the page’s`() {
        assertEquals("Riverlight" to "Dana Levi", stated("RIVERLIGHT - Dana Levi | Songbook", "Riverlight" to "Dana Levi"))
        // The songs a page links to are stated as its own is, before it or behind it.
        assertEquals("Riverlight" to "Dana Levi", stated("Riverlight akordy", "Lantern Hill" to "The Invented Band", "Riverlight" to "Dana Levi"))
        assertNull(stated("Riverlight Lyrics", "Lantern Hill" to "The Invented Band"))
        assertNull(stated("Riverlights", "River" to null))
        assertNull(stated("Riverlight"))
    }

    @Test
    fun `of several stated songs the page’s title names the one that is its own is chosen`() {
        val page = "Lantern Hill Chords by Dana Levi"
        assertEquals("Lantern Hill" to "Dana Levi", stated(page, "Hill" to "The Invented Band", "Lantern Hill" to "Dana Levi"))
        assertEquals("Lantern Hill" to "Dana Levi", stated(page, "Lantern Hill" to "The Invented Band", "Lantern Hill" to "Dana Levi"))
        // Neither a word of the artist nor one of the site is the song, however much longer than its own title.
        val own = "Run" to "The Invented Band"
        assertEquals(own, stated("Run Chords by The Invented Band | Songs for Guitar", own, "Invented" to "Dana Levi", "The Invented Band" to "Dana Levi", "Songs" to "Dana Levi"))
        assertEquals("Run" to null, stated("Run Chords by The Invented Band", "Invented" to null, "Run" to null))
    }

    @Test
    fun `a song named after its artist is the page’s only where the page’s title means the song`() {
        val named = "The Invented Band" to "The Invented Band"
        assertEquals("Riverlight" to "The Invented Band", stated("Riverlight Chords by The Invented Band", named, "Riverlight" to "The Invented Band"))
        assertNull(stated("Riverlight Chords by The Invented Band", named))
        assertEquals(named, stated("The Invented Band Chords by The Invented Band", named))
        assertEquals(named, stated("The Invented Band Chords | Songbook", named))
    }

    @Test
    fun `the page’s words are left out of a stated name but never out of a title that ends in them`() {
        assertEquals("Riverlight" to "Dana Levi", stated("Riverlight Chords by DANA LEVI | Tuner", "Riverlight chords by Dana Levi" to "Dana Levi"))
        assertEquals("Riverlight" to "Dana Levi", stated("Riverlight Chords by Dana Levi", "Riverlight chords by Dana Levi" to null))
        assertEquals("Two Chords" to "Dana Levi", stated("Two Chords - Dana Levi, Chords", "Two Chords" to "Dana Levi"))
        assertNull(stated("Chords", "Chords" to null))
    }

    @Test
    fun `an artist joined to the stated title is left out of it and two names nothing tells apart are not believed`() {
        assertEquals("Riverlight" to "Dana Levi", stated("Dana Levi - Riverlight", "Dana Levi - Riverlight" to "Dana Levi"))
        assertNull(stated("Dana Levi - Riverlight", "Dana Levi - Riverlight" to null))
        assertEquals("Riverlight" to null, stated("Riverlight", "Riverlight" to "Unknown Artist"))
    }
}
