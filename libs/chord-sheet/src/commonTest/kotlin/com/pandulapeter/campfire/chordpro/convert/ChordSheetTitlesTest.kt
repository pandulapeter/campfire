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
    fun `a Persian title starting with chords but not of the song stays whole`() {
        // "Chords of the heart", a title of its own.
        val title = "آکورد دل"
        assertEquals(title to null, ChordSheetTitles.split(title))
    }

    @Test
    fun `a heading naming the page’s kind is a page’s heading and a plain title is not`() {
        assertEquals(true, ChordSheetTitles.isPageHeading("Riverlight Chords by The Invented Band"))
        assertEquals(true, ChordSheetTitles.isPageHeading("\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd \u05dc\u05e9\u05d9\u05e8 \u05d2\u05e9\u05dd \u05e7\u05dc"))
        assertEquals(false, ChordSheetTitles.isPageHeading("Riverlight"))
        assertEquals(false, ChordSheetTitles.isPageHeading("The Invented Band - Riverlight"))
    }
}
