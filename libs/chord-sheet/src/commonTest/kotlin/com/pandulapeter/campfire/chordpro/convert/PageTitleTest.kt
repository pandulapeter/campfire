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

class PageTitleTest {

    @Test
    fun `a page title keeps its case and single spaces and an artist only after the page kind’s by`() {
        assertEquals(
            PageTitle(title = "Riverlight", artist = "The Invented Band"),
            PageTitle.of("Riverlight   Chords by The Invented Band @ Ultimate-Guitar.Com"),
        )
        assertEquals(PageTitle(title = "Stand by Me", artist = "Ben E. King"), PageTitle.of("Stand by Me Chords by Ben E. King"))
        assertEquals(PageTitle(title = "WONDERWALL", artist = "Oasis"), PageTitle.of("WONDERWALL CHORDS (ver 2) by Oasis @ Ultimate-Guitar.Com"))
        assertEquals(PageTitle(title = "Stand by Me", artist = null), PageTitle.of("Stand by Me Lyrics"))
        assertEquals(PageTitle(title = "Oasis - Wonderwall", artist = null), PageTitle.of("Oasis - Wonderwall Chords | Ultimate Guitar"))
        assertEquals(PageTitle(title = "Riverlight", artist = null), PageTitle.of("Riverlight (Official Video)"))
        assertNull(PageTitle.of(null))
        assertNull(PageTitle.of("  "))
    }

    @Test
    fun `a Hebrew page title naming chords for the song by an artist gives both`() {
        assertEquals(
            PageTitle(title = "גשם קל", artist = "דנה לוי"),
            PageTitle.of("אקורדים לשיר גשם קל של דנה לוי"),
        )
    }

    @Test
    fun `a page word inside a title is the title’s own and one ending a part of it is the page’s`() {
        assertEquals(
            PageTitle(title = "The Lost Chord", artist = "The Invented Band"),
            PageTitle.of("The Lost Chord Chords by The Invented Band @ Ultimate-Guitar.Com"),
        )
        assertEquals("Three Chords and the Truth", PageTitle.of("Three Chords and the Truth Chords by The Invented Band")?.title)
        // A site puts its own name there as often as the artist's.
        assertEquals(PageTitle("Riverlight", artist = null), PageTitle.of("Riverlight Chords - The Invented Band"))
        assertEquals("Riverlight", PageTitle.of("Chords: Riverlight")?.title)
    }

    @Test
    fun `a title nothing but page words is kept rather than lost`() {
        assertEquals(PageTitle(title = "Chords", artist = null), PageTitle.of("Chords"))
    }

    @Test
    fun `a page’s title line is read as its title is`() {
        assertEquals(PageTitle(title = "Wonderwall", artist = "Oasis"), PageTitle.of("Wonderwall Chords by Oasis"))
        assertEquals(PageTitle(title = "Hotel California", artist = null), PageTitle.of("Hotel California Chords"))
        assertEquals(PageTitle(title = "Stand by Me", artist = null), PageTitle.of("Stand by Me"))
        assertEquals(PageTitle(title = "by Eagles", artist = null), PageTitle.of("by Eagles"))
    }

    @Test
    fun `a no-break space in a title or an artist line is a space like any other`() {
        assertEquals(PageTitle("Lantern Road", "The Kettles"), PageTitle.of("Lantern\u00A0Road Chords by The\u00A0Kettles"))
        assertEquals("The Kettles & Friends", PageTitle.artistOf("The Kettles\u00A0& Friends"))
    }

    @Test
    fun `an artist line loses a leading by or a short label or the page kind and keeps any other name whole`() {
        assertEquals("Eagles", PageTitle.artistOf("by Eagles"))
        assertEquals("Oasis", PageTitle.artistOf("  Artist:  Oasis "))
        assertEquals("The Kettles", PageTitle.artistOf("As recorded by The Kettles"))
        assertEquals("The Kettles", PageTitle.artistOf("von The Kettles"))
        assertEquals("Von Kettle", PageTitle.artistOf("Von Kettle"))
        assertEquals("Omega", PageTitle.artistOf("Előadó: Omega"))
        assertEquals("Ben E. King", PageTitle.artistOf("Performed by: Ben E. King"))
        assertEquals("Stand by Me", PageTitle.artistOf("Stand by Me"))
        assertEquals("Simon & Garfunkel", PageTitle.artistOf("Simon & Garfunkel"))
        assertEquals("Words and music: Someone", PageTitle.artistOf("Words and music: Someone"))
        assertEquals("Kispál és a Borz", PageTitle.artistOf("Kispál és a Borz Chords & Tabs"))
        assertNull(PageTitle.artistOf(" - "))
    }

    @Test
    fun `a heading of two names joined by a colon is the artist and the title where the page’s own title holds both`() {
        fun named(heading: String, pageTitle: String?) = PageTitle.ofHeading(heading, isArtistKnown = false, pageTitle = pageTitle)?.let { it.title to it.artist }
        assertEquals("Riverlight" to "The Invented Band", named("The Invented Band: Riverlight chords", "The Invented Band: Riverlight tabs - example.com"))
        assertEquals("The Invented Band: Riverlight" to null, named("The Invented Band: Riverlight", null))
        assertEquals("The Invented Band: Riverlight" to null, named("The Invented Band: Riverlight", "Riverlight chords"))
        listOf("Re: Riverlight", "Hymn 23: Riverlight", "Text: Dana Levi", "Music by: Dana Levi", "Christmas Carols: Riverlight", "Riverlight lyrics: what they mean", "Dana Levi: Riverlight (Sam Ray)").forEach {
            assertEquals(it to null, named(it, it), it)
        }
        assertEquals("Riverlight" to null, named("Title: Riverlight", "Title: Riverlight"))
        assertEquals("Dana Levi: Riverlight", PageTitle.ofHeading("Dana Levi: Riverlight", isArtistKnown = true, pageTitle = "Dana Levi: Riverlight")?.title)
    }

    @Test
    fun `a page’s own title names the song by the parts that stand alone over it`() {
        fun named(pageTitle: String, opening: String, artist: String? = null, song: String = "[G]Swing along") =
            PageTitle.ofParts(pageTitle, artist, "$opening\nG      C\nSwing along", song)?.let { it.title to it.artist }
        assertEquals("Riverlight" to "Dana Levi", named("Songbook - Riverlight - Dana Levi", "Riverlight\nDana Levi"))
        assertEquals("Riverlight" to "Dana Levi", named("Dana Levi - Riverlight chords for guitar. Songbook", "Chords Dana Levi\nRiverlight", song = "[G]Riverlight on the [C]shore"))
        assertEquals("Riverlight" to "Dana Levi", named("Riverlight - Dana Levi - Songbook", "Riverlight", artist = "Dana Levi"))
        assertEquals("Riverlight" to "Dana Levi", named("Riverlight (Official Video) - Dana Levi", "Riverlight\nDana Levi"))
        assertNull(named("Riverlight (Live) - Dana Levi", "Riverlight\nDana Levi"))
        assertNull(named("Songbook: Riverlight chords", "Riverlight"))
        assertNull(named("Songbook - Riverlight - Dana Levi", "Riverlight"))
        assertNull(named("Songbook - Riverlight - Dana Levi", "Songbook\nRiverlight\nDana Levi"))
        assertNull(named("Riverlight - Songbook", "Riverlight", artist = "Dana Levi"))
    }

    @Test
    fun `an artist line is read under a label for several names and after another language’s by`() {
        assertEquals("Dana Levi", PageTitle.artistOf("Singer(s) :- Dana Levi"))
        assertEquals("Dana Levi and Sam Ray", PageTitle.artistOf("Singers; Dana Levi and Sam Ray"))
        assertEquals("Dana Levi", PageTitle.artistOf("Artists\tDana Levi"))
        assertEquals("دانا امیری", PageTitle.artistOf("از دانا امیری"))
        assertEquals("דנה לוי", PageTitle.artistOf("של דנה לוי"))
        // A longer name that opens with the letters of the word, and a title that opens with the word.
        listOf("ازاده امیری", "שלמה לוי", "Vonda Levi").forEach { assertEquals(it, PageTitle.artistOf(it)) }
        listOf("از باران و فانوس", "של מי הפנס").forEach { assertEquals(PageTitle(it, artist = null), PageTitle.ofHeading(it, isArtistKnown = false)) }
    }

    @Test
    fun `a line heading the song names its artist first unless another line names the artist`() {
        assertEquals(PageTitle("Riverlight", "The Invented Band"), PageTitle.ofHeading("The Invented Band - Riverlight Chords", isArtistKnown = false))
        assertEquals(PageTitle("Riverlight - The Invented Band", artist = null), PageTitle.ofHeading("Riverlight - The Invented Band", isArtistKnown = true))
        assertNull(PageTitle.ofHeading(" ", isArtistKnown = false))
        assertNull(PageTitle.artistOf("Christmas Carols"))
    }
}
