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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageTitleLinesTest {

    private fun line(text: String, size: Float = 1f, isHeading: Boolean = false, isKept: Boolean = false) = PageTitleLines.Line(text, size, isHeading, isKept)

    private val song = listOf(line(""), line("Em7   G", isKept = true), line("Lanterns swing along", isKept = true), line("the hill", isKept = true), line("and over", isKept = true))

    private fun named(pageTitle: String, vararg over: PageTitleLines.Line) = (over.toList() + song).let { lines ->
        PageTitleLines.of(pageTitle, lines)?.let { found -> lines[found.title].text to found.artist?.let { lines[it].text } }
    }

    @Test
    fun `the line set apart over the song that the page’s own title holds too is the title`() {
        assertEquals("Riverlight" to null, named("Songbook - Riverlight", line("Songs"), line("Riverlight", size = 1.8f), line("Print")))
        assertEquals("Riverlight" to null, named("Riverlight akordi | Songbook", line("Riverlight", isHeading = true)))
        assertEquals("夕凪" to null, named("夕凪（リバー） / コード譜 - Songbook", line("夕凪", size = 1.4f)))
        assertEquals("Dana Levi - Riverlight" to null, named("Riverlight (Live) - Dana Levi akordi", line("Dana Levi - Riverlight", isHeading = true)))
    }

    @Test
    fun `the artist is right under the title or a heading right over it`() {
        assertEquals("Riverlight" to "Dana Levi", named("Riverlight - Dana Levi", line("Riverlight", size = 2f), line("Dana Levi")))
        assertEquals("Riverlight" to "Dana Levi", named("Riverlight akordi - Dana Levi | Songbook", line("Dana Levi", isHeading = true), line("Riverlight", size = 2f)))
        assertEquals("Riverlight" to null, named("Riverlight - Dana Levi", line("Dana Levi"), line("Riverlight", size = 2f)))
        // What a colon sets off behind a title says what the page is.
        assertEquals("Riverlight" to null, named("Riverlight: Songs for Children", line("Riverlight", size = 2f), line("Songs for Children", size = 1.5f)))
        // A line the song keeps is the artist's only where it is set apart, as it may be sung.
        assertEquals("Riverlight" to null, named("Riverlight - Along the shore", line("Riverlight", size = 2f), line("Along the shore", isKept = true)))
    }

    @Test
    fun `of the lines naming the song the largest near it is its title`() {
        assertEquals("Riverlight" to null, named("Riverlight - Verse of Riverlight", line("Riverlight", size = 2f), line("Print"), line("Verse of Riverlight", size = 1.2f)))
        assertEquals("Riverlight" to null, named("Songbook - Riverlight", line("Songbook", size = 3f), line("Home"), line("Songs"), line("Artists"), line("Riverlight", size = 1.5f)))
    }

    @Test
    fun `of two lines as large the one the page’s own title names first is its title`() {
        val title = line("Riverlight", size = 2f, isHeading = true)
        val artist = line("Dana Levi", size = 2f, isHeading = true)

        assertEquals("Riverlight" to "Dana Levi", named("Riverlight - Dana Levi | Songbook", title, artist))
        assertEquals("Riverlight" to "Dana Levi", named("Riverlight - Dana Levi | Songbook", artist, title))
        // Both in one part of it say nothing by their order, and the nearer one is the song's.
        assertEquals("Riverlight" to null, named("Akordi do pesme Riverlight - Dana Levi", line("Akordi do pesme", size = 2f), line("Riverlight", size = 2f)))
    }

    @Test
    fun `a line that is not set apart or that the page’s title does not set apart names nothing`() {
        assertNull(named("Riverlight - Songbook", line("Riverlight")))
        assertNull(named("Riverlight - Songbook", line("Lantern Hill", size = 2f)))
        assertNull(named("All about Riverlight tonight", line("Riverlight", size = 2f)))
        assertNull(named("Riverlight chords", line("Chords", size = 2f)))
        // The page's own title credits the song to it.
        assertNull(named("Riverlight von Dana Levi", line("Dana Levi", size = 2f)))
        assertNull(named("Riverlight - Songbook", line("Riverlight - Songbook", size = 2f)))
        assertNull(PageTitleLines.of("Riverlight", listOf(PageTitleLines.Line("Riverlight", null, isHeading = false, isKept = false)) + song))
    }

    @Test
    fun `the lines stand in for a missing title or artist but not for one read as well`() {
        val lines = listOf(line("Riverlight", size = 2f), line("Dana Levi", size = 1.2f), line("Photo: Lantern Hill", size = 0.8f)) + song
        val found = PageTitleLines.of("Riverlight - Dana Levi", lines)!!

        assertTrue(found.isBetterThan(null, null))
        assertTrue(found.isBetterThan("Riverlight", null))
        assertTrue(found.isBetterThan("Lantern Hill", null))
        assertTrue(found.isBetterThan("Dana Levi", null))
        assertFalse(found.isBetterThan("Riverlight", "Dana Levi"))
        assertFalse(found.isBetterThan("Lantern Hill", "Riverlight"))
        assertFalse(found.isBetterThan("Lantern Hill", "Riverlight Millers"))
        assertFalse(found.isBetterThan("Riverlight Tonight", null))
        assertFalse(found.isBetterThan("Nowhere on the Page", null))
    }
}
