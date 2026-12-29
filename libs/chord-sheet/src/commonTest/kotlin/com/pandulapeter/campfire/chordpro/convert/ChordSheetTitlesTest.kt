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
import kotlin.test.assertTrue

class ChordSheetTitlesTest {

    @Test
    fun `a Hebrew heading naming chords for the song by an artist gives the title and the artist`() {
        // "Chords for the song Light Rain by Dana Levi".
        assertEquals(
            "גשם קל" to "דנה לוי",
            ChordSheetTitles.split("אקורדים לשיר גשם קל של דנה לוי"),
        )
    }

    @Test
    fun `a Hebrew heading naming lyrics and chords takes the artist after the last of`() {
        // "Lyrics and chords for the song A Song of Spring by Dana Levi": the title has an "of" of its own.
        assertEquals(
            "שיר של אביב" to "דנה לוי",
            ChordSheetTitles.split(
                "מילים ואקורדים לשיר " +
                    "שיר של אביב של דנה לוי",
            ),
        )
    }

    @Test
    fun `a title keeps no run of spaces a page’s layout left in it`() {
        assertEquals("harbour lights (from Dave)", ChordSheetText.headerValue(" harbour lights   (from\t Dave)\n"))
    }

    @Test
    fun `a Hebrew heading naming no artist is the title alone`() {
        assertEquals(
            "גשם קל" to null,
            ChordSheetTitles.split("אקורדים לשיר גשם קל"),
        )
    }

    @Test
    fun `a Hebrew title starting with chords but not for the song stays whole`() {
        // "Chords of the heart", a title of its own.
        val title = "אקורדים של הלב"
        assertEquals(title to null, ChordSheetTitles.split(title))
    }

    @Test
    fun `a Persian heading naming chords for the song by an artist gives the title and the artist`() {
        // "Guitar chords of the song Light Rain by Dana Amiri".
        assertEquals("باران آرام" to "دانا امیری", ChordSheetTitles.split("آکورد گیتار آهنگ باران آرام از دانا امیری"))
    }

    @Test
    fun `a Persian heading naming lyrics and chords takes the artist after the last of`() {
        // "Lyrics and chords of the song Far from Home by Dana Amiri": the title has an "of" of its own.
        assertEquals("دور از خانه" to "دانا امیری", ChordSheetTitles.split("متن و آکورد آهنگ دور از خانه از دانا امیری"))
    }

    @Test
    fun `two names joined by a dash are the artist and the title`() {
        assertEquals("Riverlight" to "The Invented Band", ChordSheetTitles.split("The Invented Band - Riverlight"))
        assertEquals("Riverlight" to null, ChordSheetTitles.split("Riverlight - song sheet"))
        assertEquals("Three Chords and the River" to "The Millers", ChordSheetTitles.split("The Millers - Three Chords and the River"))
        assertEquals("Psalm 23: The Lord" to null, ChordSheetTitles.split("Psalm 23: The Lord"))
        assertEquals("Riverlight" to "The Invented Band", ChordSheetTitles.split("The Invented Band - Riverlight Chords"))
    }

    @Test
    fun `a line far above the song is not guessed to be its title`() {
        fun convert(under: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("Songs Artists Tabs\n$under\nCapo: 2\nTempo: 96\n\n\n\nAm      C\nThe river runs by")).single()

        assertTrue("{title" !in convert("Key: Am") && "Songs Artists Tabs\n" in convert("Key: Am"), convert("Key: Am"))
        assertTrue("{title: Riverlight}" in convert("Title: Riverlight") && "{title: Songs" !in convert("Title: Riverlight"), convert("Title: Riverlight"))
    }

    @Test
    fun `a name under the title is kept beside a labelled one`() {
        val lines = mapOf("The Invented Band\nSinger: Dana Levi" to listOf("The Invented Band", "Dana Levi"), "by John Newton\nArtist: Dana Levi" to listOf("John Newton", "Dana Levi"), "Künstler: Dana Levi" to listOf("Dana Levi"))
        for ((under, names) in lines) {
            val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("Riverlight on the Hill\n$under\n\nAm      C\nThe river runs by")).single()
            assertTrue(names.all { "{artist: $it}" in song }, song)
        }
    }

    @Test
    fun `the title standing alone again before the song is left out and sung on it is a lyric`() {
        fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()
        assertEquals("{title: Riverlight}\n\n[G]Lantern[C]s on the hill\n", convert("Riverlight Chords\n\nRiverlight\n\nG      C\nLanterns on the hill"))
        assertEquals(true, "\nRiverlight\nand" in convert("Riverlight Chords\n\nRiverlight\nand rain\n\nG      C\nLanterns on the hill"))
        assertEquals(true, "\nRiverlight\n\n" in convert("Riverlight Chords\n\nSwing along the shore\nand sing\n\nRiverlight\n\nG      C\nLanterns on the hill"))
    }

    @Test
    fun `the lines a page restates its header with are left out and a line sung after the title is not`() {
        fun convert(opening: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("$opening\n\nG      C\nLanterns on the hill"), guessesTitle = false, knownTitle = PageTitle("Riverlight", "Dana Levi")).single()
        val song = "[G]Lantern[C]s on the hill\n"
        listOf(
            "Riverlight Chords",
            "Riverlight by Dana Levi",
            "Riverlight Chords by Dana Levi\nDana Levi",
            "Riverlight\nby Dana Levi",
            "Dana Levi\n\nRiverlight Chords & Tabs",
            "Riverlight Chords\n\nRiverlight\nDana Levi",
            "Chords Dana Levi\nRiverlight",
        ).forEach { assertEquals(song, convert(it), it) }
        listOf("Riverlight Chords by Sam Ray", "Riverlight, riverlight", "Riverlight\nand rain", "Swing along\n\nRiverlight Chords", "Dana Levi\nand rain", "Text: Dana Levi", "Music: Dana Levi").forEach {
            assertEquals("$it\n\n$song", convert(it), it)
        }
        val named = ChordSheetConverter.convert(ChordSheet.ofPlainText("Riverlight\nRiverlight\nand rain\n\nG      C\nLanterns on the hill"), guessesTitle = false, knownTitle = PageTitle("Riverlight", "Riverlight")).single()
        assertEquals("Riverlight\nRiverlight\nand rain\n\n$song", named)
    }

    @Test
    fun `one small letter under a title is no artist and a capital is`() {
        fun convert(under: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("Riverlight\n$under\n\nG      C\nLanterns on the hill")).single()
        // A score printed as text sets a syllable on a line of its own.
        val song = convert("m")
        assertEquals(true, song.startsWith("{title: Riverlight}\n") && "{artist" !in song && "\nm\n" in song, song)
        assertEquals("{title: Riverlight}\n{artist: M}\n\n[G]Lantern[C]s on the hill\n", convert("M"))
    }

    @Test
    fun `sheets of one song for two instruments keep their titles apart`() {
        listOf("Riverlight (Bass)", "Riverlight (Guitar)", "Riverlight (1984)").forEach { assertEquals(it to null, ChordSheetTitles.split(it)) }
    }

    @Test
    fun `a credit naming the artist again stays under the header`() {
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("Riverlight\nDana Levi\n\nText: Dana Levi\n\nG      C\nLanterns on the hill")).single()
        assertEquals("{title: Riverlight}\n{artist: Dana Levi}\n\nText: Dana Levi\n\n[G]Lantern[C]s on the hill\n", song)
    }

    @Test
    fun `a heading naming the page’s kind is a page’s heading and a plain title is not`() {
        assertEquals(true, ChordSheetTitles.isPageHeading("Riverlight Chords by The Invented Band"))
        assertEquals(true, ChordSheetTitles.isPageHeading("\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd \u05dc\u05e9\u05d9\u05e8 \u05d2\u05e9\u05dd \u05e7\u05dc"))
        assertEquals(false, ChordSheetTitles.isPageHeading("Riverlight"))
        assertEquals(false, ChordSheetTitles.isPageHeading("The Invented Band - Riverlight"))
    }
}
