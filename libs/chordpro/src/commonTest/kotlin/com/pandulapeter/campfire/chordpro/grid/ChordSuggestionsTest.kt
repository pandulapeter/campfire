/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordSuggestionsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun lineOf(text: String, words: String) = ChordProLines.splitLines(text).indexOfFirst { it.contains(words) }

    private fun atPlace(text: String, words: String, position: Int, bracket: Int? = null, key: String? = null) = ChordSuggestions.atLyricPlace(
        blocks = ChordProSongBlocks.blocksOf(text),
        grids = ChordProGridSections.sectionsOf(text),
        key = key,
        line = lineOf(text, words),
        position = position,
        bracket = bracket,
    )

    private val song = text(
        "{start_of_verse}",
        "[G]Paper boat on the [Em]river",
        "[C]Drifting [D]home",
        "{end_of_verse}",
        "",
        "{start_of_chorus}",
        "[C]Hold on, [G]hold on",
        "{end_of_chorus}",
        "",
        "{start_of_verse}",
        "Lanterns on the water",
        "Glowing low",
        "{end_of_verse}",
    )

    @Test
    fun `verse 2 gets verse 1’s chord at each place first`() {
        assertEquals("G", atPlace(song, "Lanterns", position = 0).first())
        val added = song.replace("Lanterns on", "[G]Lanterns on")
        assertEquals("Em", atPlace(added, "Lanterns", position = 10).first())
        assertEquals("C", atPlace(added, "Glowing", position = 0).first())
    }

    @Test
    fun `a chorus takes its twin from another chorus and never from a verse`() {
        val twoChoruses = song + text("", "{start_of_chorus}", "Hold on, hold on", "{end_of_chorus}")
        assertEquals("C", atPlace(twoChoruses, "Hold on, hold on", position = 0).first())
    }

    @Test
    fun `a later section of the same kind is the twin where no earlier one is`() {
        val first = text("{start_of_verse}", "Paper boat", "{end_of_verse}", "", "{start_of_verse}", "[Am]Lanterns", "{end_of_verse}")
        assertEquals("Am", atPlace(first, "Paper boat", position = 0).first())
    }

    @Test
    fun `the chords following the chord before come next with the most frequent first`() {
        val text = text(
            "[A]One [D]two [A]three [E]four [A]five [D]six",
            "",
            "[A]Here",
        )
        assertEquals(listOf("D", "E"), atPlace(text, "Here", position = 4).take(2))
    }

    @Test
    fun `the section’s chords come before the song’s each by how often it is written`() {
        val text = text(
            "{start_of_verse}",
            "[F]a [F]b [Bb]c [Bb]d [Bb]e",
            "{end_of_verse}",
            "",
            "{start_of_chorus}",
            "[Am]f [Am]g [Am]h [Am]i [Dm]j",
            "x",
            "{end_of_chorus}",
        )
        assertEquals(listOf("Am", "Bb", "F", "Dm"), atPlace(text, "x", position = 0))
    }

    @Test
    fun `a major key offers I IV V vi ii and iii`() {
        assertEquals(listOf("G", "C", "D", "Em", "Am", "Bm"), atPlace(text("Paper boat"), "Paper", position = 0, key = "G"))
    }

    @Test
    fun `a minor key offers i iv v VI VII III and the major V`() {
        assertEquals(listOf("Am", "Dm", "Em", "F", "G", "C", "E"), atPlace(text("Paper boat"), "Paper", position = 0, key = "Am"))
    }

    @Test
    fun `a song with no chords and no key is offered the chords most songs start with`() {
        assertEquals(listOf("G", "C", "D", "Em", "Am", "F"), atPlace(text("Paper boat"), "Paper", position = 0))
        assertEquals(listOf("G"), atPlace(text("[G]Paper boat"), "Paper", position = 6))
        assertEquals(emptyList(), atPlace(text("[1]Paper boat"), "Paper", position = 6), "Chords by name in a song of numbers.")
    }

    @Test
    fun `annotations and marks are never suggested`() {
        val text = text("[*Riff]Paper [G]boat [N.C.]on", "", "Lanterns")
        assertEquals(listOf("G"), atPlace(text, "Lanterns", position = 0))
    }

    @Test
    fun `no more than eight are offered`() {
        val text = text("[C]a [D]b [E]c [F]d [G]e [A]f [B]g [Cm]h [Dm]i [Em]j", "", "x")
        assertEquals(ChordSuggestions.MAX_COUNT, atPlace(text, "x", position = 0).size)
    }

    @Test
    fun `one chord spelled two ways is offered once as the song writes it`() {
        val text = text("[Db]a [Bbm]b", "", "x")
        val suggestions = atPlace(text, "x", position = 0, key = "C#")
        assertEquals(listOf("Db", "Bbm"), suggestions.filter { it == "Db" || it == "C#" || it == "Bbm" || it == "A#m" })
    }

    @Test
    fun `the chord the place holds is left out and the one before it comes last`() {
        val text = text("[G]Paper [C]boat [D]on the river", "", "[G]Lanterns [C]on")
        val suggestions = atPlace(text, "Lanterns", position = 9, bracket = 1, key = "G")
        assertTrue("C" !in suggestions)
        assertEquals("G", suggestions.last())
    }

    @Test
    fun `the chord before stays first where the twin names it`() {
        val text = text("{start_of_verse}", "[G]Paper [G]boat", "{end_of_verse}", "", "{start_of_verse}", "[G]Lanterns on", "{end_of_verse}")
        assertEquals("G", atPlace(text, "Lanterns", position = 9).first())
    }

    @Test
    fun `a bar gets the grid’s chords and the followers of the bar before`() {
        val text = text("{start_of_grid: Intro}", "| Am | F | C | G |", "| Am | F | Dm | E |", "{end_of_grid}")
        val suggestions = ChordSuggestions.atBar(
            blocks = ChordProSongBlocks.blocksOf(text),
            grids = ChordProGridSections.sectionsOf(text),
            key = null,
            environment = 0,
            chordBefore = "Am",
            chord = "F",
        )
        assertEquals(listOf("C", "G", "Dm", "E", "Am"), suggestions)
    }
}
