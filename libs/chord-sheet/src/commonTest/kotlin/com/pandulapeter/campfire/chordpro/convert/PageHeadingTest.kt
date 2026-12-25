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

class PageHeadingTest {

    private fun assertNames(title: String, artist: String?, vararg lines: String) = lines.forEach { line ->
        assertEquals(title to artist, PageHeading.of(line).let { it.title to it.artist }, line)
    }

    @Test
    fun `the words for what a page holds are left off the title in every language`() = assertNames(
        "Riverlight",
        null,
        "Riverlight Guitar Chords",
        "Riverlight – Chords & Lyrics (ver 2)",
        "Riverlight Chords, Tabs, and Lyrics".replace(", and", " and"),
        "Riverlight (Ukulele Chords)",
        "Riverlight chordsver. 1",
        "Riverlight – Gitártab és Akkordok",
        "Riverlight Akkorde und Text",
        "Riverlight - Acordes para guitarra",
        "Riverlight - Cifra",
        "Riverlight: accordi chitarra e testo",
        "Riverlight accords guitare",
        "Riverlight - tekst i chwyty",
        "Riverlight akordy a text",
        "Riverlight versuri și acorduri",
        "Riverlight akkoorden",
        "Riverlight - акорди, текст",
        "Riverlight - συγχορδίες",
        "Chords: Riverlight",
        "Paroles de la chanson Riverlight",
    )

    @Test
    fun `an ordinary word ending a title and a kind word inside one are the title’s own`() {
        listOf("Riverlight (Chords + Romanized Lyrics)", "The Lost Chord", "Kontext", "Three Chords and the Truth", "Meine Noten", "A Capella Letra", "Text for a Lantern").forEach { assertNames(it, null, it) }
    }

    @Test
    fun `the name after a page’s kind is the artist and one after a bare by is not`() {
        assertNames(
            "Riverlight",
            "The Invented Band",
            "Riverlight Chords & Tabs by The Invented Band",
            "Riverlight Chords (ver 3) by The Invented Band",
            "Riverlight akkoorden van The Invented Band".replace(" van ", " by "),
            "Riverlight Akkorde von The Invented Band",
            "Riverlight Acordes por The Invented Band",
            "Paroles de la chanson Riverlight par The Invented Band",
            "Riverlight Chords - The Invented Band",
            "“Riverlight” by The Invented Band Ukulele Chords",
        )
        assertNames("Stand by the River", null, "Stand by the River")
        assertNames("(Down by) The River", "The Invented Band (UK)", "(Down by) The River Chords by The Invented Band (UK)")
        assertNames("Riverlight", "Dana Levi", "Riverlight Chords (Easy) – Dana Levi")
        assertNames("Golden Chords (Trio) - Riverlight", null, "Golden Chords (Trio) - Riverlight Chords")
        assertNames("Stand by the River", null, "Chords: Stand by the River")
        assertNames("La Guitarra", "The Invented Band", "La Guitarra Acordes por The Invented Band")
    }

    @Test
    fun `a Persian heading opening with chords gives the title and the artist after the last of`() {
        // "Chords Light Rain" and "Chords Far from Home from Dana Amiri".
        assertNames("باران آرام", null, "آکورد باران آرام")
        assertNames("دور از خانه", "دانا امیری", "آکورد دور از خانه از دانا امیری")
    }

    @Test
    fun `a Hebrew heading with a dash after the title gives the title first`() {
        // "Chords for the song Light Rain - Dana Levi".
        assertNames("גשם קל", "דנה לוי", "אקורדים לשיר גשם קל - דנה לוי")
    }

    @Test
    fun `a label a number quotation marks and a site’s ornament are no part of the title`() {
        assertNames("Riverlight", null, "Title: Riverlight", "Cím: Riverlight", "12. Riverlight", "“Riverlight”", "Riverlight ♫", "Riverlight,", "Riverlight | Songs")
        assertNames("Riverlight - The Invented Band", null, "12 - Riverlight - The Invented Band")
        assertNames("1979 - The Invented Band", null, "1979 - The Invented Band")
        assertNames("99 Lanterns", null, "99 Lanterns")
        assertNames("1000 Lanterns Down", null, "1000 Lanterns Down")
    }

    @Test
    fun `brackets about the record or the instrument are told from any others and left to the caller`() {
        listOf("Riverlight (1984)", "Riverlight (1940-1945)", "Riverlight [OFFICIAL MUSIC VIDEO]", "Riverlight (Lyric Video)", "Riverlight (Guitar)").forEach {
            assertEquals("Riverlight", PageHeading.withoutAside(it), it)
            assertNames(it, null, it)
        }
        listOf("Riverlight (Live)", "Riverlight (Summer 1984)", "Riverlight (Take Me Down)", "1979 (1995)", "(1984) Riverlight", "Lantern 1984").forEach { assertEquals(it, PageHeading.withoutAside(it), it) }
    }

    @Test
    fun `a known artist is cut from a title only where something joins the two`() {
        listOf("The Invented Band - Riverlight", "Riverlight – The Invented Band", "Riverlight (The Invented Band)", "Riverlight by The Invented Band", "The Invented Band: Riverlight").forEach {
            assertEquals("Riverlight", PageHeading.without(it, "The Invented Band"), it)
        }
        assertEquals("Lantern, little lantern", PageHeading.without("Lantern, little lantern (Lantern)", "Lantern"))
        assertEquals("Hey Bo Riverman", PageHeading.without("Hey Bo Riverman", "Bo Riverman"))
        assertEquals("Riverman", PageHeading.without("Riverman", "Riverman"))
    }
}
