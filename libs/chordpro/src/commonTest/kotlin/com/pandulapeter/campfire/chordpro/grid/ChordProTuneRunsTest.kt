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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProTuneRunsTest {

    @Test
    fun `an abc run inside a verse is numbered in file order with the standalone ones`() {
        val text = listOf(
            "{start_of_verse}", "[C]la",
            "{start_of_abc}", "X:1", "G4|", "{end_of_abc}",
            "{start_of_abc}", "X:2", "D4|", "{end_of_abc}",
            "{start_of_ly}", "\\relative c' { c4 }", "{end_of_ly}",
            "{end_of_verse}",
            "{start_of_abc}", "X:3", "{end_of_abc}",
        ).joinToString("\n")
        val song = ChordProParser.parse(text)
        val verbatim = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Verbatim>()

        assertEquals(listOf(0, 0, 1, 1, null, 2), verbatim.map { it.tune })
        assertEquals(listOf("X:1\nG4|", "X:2\nD4|", "X:3"), ChordProTunes.tunesOf(song).map { it.text })
    }

    @Test
    fun `the tunes and the text edits count the same tunes`() {
        val texts = listOf(
            "{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}",
            "{start_of_verse}\n[C]la\n{start_of_abc}\nX:1\nC|\n{end_of_abc}\n{end_of_verse}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_verse}\n{start_of_abc}\nX:1\nC|\n{end_of_abc}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}\n{end_of_verse}\n{start_of_abc}\nX:3\nE|\n{end_of_abc}",
            "{start_of_abc}\n{end_of_abc}\n{start_of_abc}\nX:1\nC|\n{end_of_abc}",
            "{start_of_abc}\n\n\n{end_of_abc}\n{start_of_abc}\nX:1\nC|\n{end_of_abc}",
            "{start_of_abc}\nX:1\n# a note\nC|\n{end_of_abc}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_abc}\nX:1\n{comment: Twice}\nC|\n{end_of_abc}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_abc}\nX:1\n{tempo: 120}\nC|\n{end_of_abc}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_verse}\n[C]la\n{start_of_abc}\nX:1\n{comment: Twice}\nC|\n{end_of_abc}\n{end_of_verse}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_verse}\n[C]la\n{start_of_abc}\nX:1\n{tempo: 120}\nC|\n{end_of_abc}\n{end_of_verse}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
            "{start_of_chorus}\n[C]la\n{start_of_abc}\nX:1\nC|\n{end_of_abc}\n{end_of_chorus}\n{chorus}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}",
        )
        texts.forEach { text ->
            val tunes = ChordProTunes.tunesOf(ChordProParser.parse(text))
            assertEquals(ChordProTunes.stylesOf(text).size, tunes.size, text)
            val firstLines = text.lines().withIndex().filter { it.value.startsWith("X:") }.map { it.index }
            assertEquals(tunes.indices.toList(), firstLines.map { ChordProTunes.environmentAt(text, it) }, text)
            assertEquals(tunes.indices.toList(), firstLines.map(ChordProTunes.environmentsIn(text)::get), text)
        }
    }

    @Test
    fun `a style picked for the tune after a section of two tunes is written into its own block`() {
        val text = "{start_of_verse}\n{start_of_abc}\nX:1\nC|\n{end_of_abc}\n{start_of_abc}\nX:2\nD|\n{end_of_abc}\n{end_of_verse}\n" +
            "{start_of_abc}\nX:3\nE|\n{end_of_abc}"
        val styled = ChordProTunes.withTuneStyle(text, environment = 2, styleName = "Waltz")

        assertEquals(text.replace("{start_of_abc}\nX:3", "{start_of_abc}\n{x_campfire_style: Waltz}\nX:3"), styled)
        assertEquals(listOf(null, null, "Waltz"), ChordProTunes.stylesOf(styled))
    }

    @Test
    fun `a tune’s text runs from its first line to its last`() {
        assertEquals("X:1\nK:C\nC|", ChordProTunes.tunesOf(ChordProParser.parse("{start_of_abc}\n\nX:1\nK:C\nC|\n\n{end_of_abc}")).single().text)
        assertEquals("X:1\n\nC|", ChordProTunes.tunesOf(ChordProParser.parse("{start_of_abc}\nX:1\n\nC|\n{end_of_abc}")).single().text)
    }

    @Test
    fun `a nested tune is named by its title and a standalone one by its label first`() {
        val song = ChordProParser.parse(
            "{start_of_verse: Intro}\n{start_of_abc}\nX:1\nT:Inner\nC|\n{end_of_abc}\n{end_of_verse}\n" +
                "{start_of_abc: Jig}\nX:2\nT:Outer\nD|\n{end_of_abc}",
        )

        assertEquals(mapOf(0 to "Inner", 1 to "Jig"), ChordProTunes.namesOf(song))
    }

    @Test
    fun `a tune separated by blank lines is cut into the pieces the page draws each at its start in the tune`() {
        val first = "X:1\nM:4/4\nL:1/4\nK:G\nG A B c|"
        val second = "X:2\nM:4/4\nL:1/4\nK:D\nD E F G|"
        val song = ChordProParser.parse("{start_of_abc}\n$first\n\n$second\n{end_of_abc}")

        assertEquals(listOf(listOf(TunePiece(first, 0), TunePiece(second, "$first\n\n".length))), ChordProTunes.piecesOf(song))
        assertEquals("$first\n\n$second", ChordProTunes.tunesOf(song).single().text)
    }

    @Test
    fun `a tune cut by a comment is drawn as two pieces with the second where it goes on`() {
        val song = ChordProParser.parse("{start_of_abc}\nX:1\nK:C\n{comment: Twice}\nC|\n{end_of_abc}")

        assertEquals(listOf(listOf(TunePiece("X:1\nK:C", 0), TunePiece("C|", "X:1\nK:C\n".length))), ChordProTunes.piecesOf(song))
    }
}
