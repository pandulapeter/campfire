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

class ChordSheetChordListTest {

    private val song = "G                D\nWalking down the road\nEm             C\nWalking up the hill"
    private val written = "[G]Walking down the [D]road\n[Em]Walking up the [C]hill\n"

    private fun converted(sheet: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet)).single()

    @Test
    fun `a list of the song’s chords is left out with blank lines between its names`() {
        assertEquals(written, converted("$song\n\nG\n\nD\n\nEm\n\nC"))
    }

    @Test
    fun `a list before the song may name a chord it never plays`() {
        assertEquals(written, converted("G\nD\nEm\nAm\n\n$song"))
        // Three names are too few to spare one.
        assertEquals("G\nD\nAm\n\n$written", converted("G\nD\nAm\n\n$song"))
    }

    @Test
    fun `a list on the line of its label goes only where the song plays every chord in it`() {
        assertEquals(written, converted("Chords: G, D, Em, C\n\n$song"))
        assertEquals(true, "Bm" in converted("Chords: G, D, Bm\n\n$song"))
    }

    @Test
    fun `an intro in bars under a title that says the page holds chords is the song’s`() {
        for (intro in listOf("| G | D | Em | C |", "G | D | Em | C")) {
            val converted = converted("Riverlight chords\n$intro\n\n$song")
            assertEquals(written.split("Em").size + 1, converted.split("Em").size, converted)
        }
    }

    @Test
    fun `a few chords one a line after the last row are its last bars unless they name most of the song’s`() {
        val lines = "$song\nAm               F\nWalking to the sea\n\nG\nD\nC"
        assertEquals(true, converted(lines).trimEnd().endsWith("C") || converted(lines).trimEnd().endsWith("[C]"), converted(lines))
        assertEquals(false, "\nD\n" in converted("$song\n\nG\nD\nC"))
    }

    @Test
    fun `the first of two ways to hold a chord defines it and the bracketed label goes with the list`() {
        assertEquals(
            "{define: Em base-fret 1 frets 0 2 2 0 0 0}\n{define: C base-fret 1 frets x 3 2 0 1 0}\n\n$written",
            converted("[Chords]\nEm 022000 or 079987\nC x32010\n\n$song"),
        )
    }

    @Test
    fun `the chords a part is played on are no list of the song’s`() {
        val lines = "Intro chords: Em C G D\n\nEm   C\nWalking down the road\nG    D\nAll the day"
        assertEquals(true, "Intro chords" in converted(lines), converted(lines))
    }

    @Test
    fun `bars a blank line apart after the last row are played and no list`() {
        val lines = "C G Am F\nWalking down the road\n\nC\n\nG\n\nAm\n\nF\n\nWalking home"
        assertEquals(true, "C\n\nG\n\nAm\n\n" in converted(lines), converted(lines))
    }

    @Test
    fun `a list opening with a name no chord row reads is still a list`() {
        val result = converted("A7\nA7(13-)\nAm\nC\nD\nG\n\nAm   C\nWalking down the road\nD    G   A7\nAll the day")
        assertEquals(false, "[G]\n" in result.substringBefore("Walking"), result)
    }

    @Test
    fun `bars a blank line apart between two verses of single chords are no list`() {
        val lines = "Em\nWalking down\nD\nthe road\nC\nand up\n\nEm\n\nD\n\nC\n\nEm\nWalking on\n\nC   D   Em"
        assertEquals(true, "D\n" in converted(lines).lines().dropWhile { "and up" !in it }.joinToString("\n") { it.trim('[', ']') }.substringBefore("Walking on"), converted(lines))
    }
}
