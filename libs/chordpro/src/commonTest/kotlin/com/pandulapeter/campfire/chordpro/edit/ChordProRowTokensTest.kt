/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProRowTokensTest {

    private fun rowOf(line: String) = "{title: Song}\n$line\nSung words\n"

    private fun lineOf(text: String) = text.split("\n")[1]

    /** What the parser reads the row as: each chord's name, a mark's in bars, and whether the row still has no words. */
    private fun readingOf(text: String): Pair<List<String>, Boolean> {
        val lyrics = ChordProParser.parseLyrics(lineOf(text))
        return lyrics.chords.map { if (it.isMark) "|${it.name}|" else it.name } to ChordProRowTokens.isChordRow(lyrics)
    }

    private fun assertRow(expected: List<String>, text: String) = assertEquals(expected to true, readingOf(text))

    private fun lyricsOf(line: String): ChordProLine.Lyrics = ChordProParser.parseLyrics(line)

    @Test
    fun `a mark added after the last chord stays a mark of the row`() {
        val added = ChordProRowTokens.withMarkAdded(rowOf("[G] [C]"), line = 1, position = 99, mark = "x4")
        assertEquals("[G] [C] x4", lineOf(added))
        assertRow(listOf("G", "C", "|x4|"), added)
    }

    @Test
    fun `a mark added between tokens touching each other is parted from both`() {
        val added = ChordProRowTokens.withMarkAdded(rowOf("x4[C]"), line = 1, position = 0, mark = "|")
        assertEquals("x4 | [C]", lineOf(added))
        assertRow(listOf("|x4|", "|||", "C"), added)
    }

    @Test
    fun `a mark added inside another mark lands after it`() {
        val added = ChordProRowTokens.withMarkAdded(rowOf("[G] x4 [C]"), line = 1, position = 2, mark = "|")
        assertRow(listOf("G", "|x4|", "|||", "C"), added)
    }

    @Test
    fun `a mark is never added to a line of words`() {
        val text = rowOf("[G]Sung words")
        assertEquals(text, ChordProRowTokens.withMarkAdded(text, line = 1, position = 99, mark = "x2"))
    }

    @Test
    fun `a word that is no mark is never written as one`() {
        val text = rowOf("[G] [C]")
        assertEquals(text, ChordProRowTokens.withMarkAdded(text, line = 1, position = 99, mark = "twice"))
        val marked = rowOf("[G] x2")
        assertEquals(marked, ChordProRowTokens.withMarkNamed(marked, line = 1, mark = 0, name = "twice"))
    }

    @Test
    fun `a mark renamed keeps every other character`() {
        assertEquals("|: [G]  [C] :| x3", lineOf(ChordProRowTokens.withMarkNamed(rowOf("|: [G]  [C] :| x2"), line = 1, mark = 2, name = "x3")))
    }

    @Test
    fun `a mark moved lands between tokens and keeps the row`() {
        val moved = ChordProRowTokens.withMarkMoved(rowOf("[G] [C] [D] x4"), line = 1, mark = 0, position = 1)
        assertRow(listOf("G", "C", "|x4|", "D"), moved)
        val first = ChordProRowTokens.withMarkMoved(rowOf("[G] [C] |"), line = 1, mark = 0, position = 0)
        assertRow(listOf("G", "|||", "C"), first)
    }

    @Test
    fun `a chord moved on a marked row never lands inside a mark`() {
        val text = rowOf("[G] x4 [C]")
        assertEquals(text, ChordProLyricChords.withChordMoved(text, line = 1, bracket = 1, position = 5))
        val back = ChordProLyricChords.withChordMoved(text, line = 1, bracket = 1, position = 0)
        assertRow(listOf("G", "C", "|x4|"), back)
    }

    @Test
    fun `a chord added on a marked row stands between tokens`() {
        val added = ChordProLyricChords.withChordAdded(rowOf("[G] x4"), line = 1, position = 5, name = "D")
        assertRow(listOf("G", "|x4|", "D"), added)
        val bracket = ChordProLyricChords.bracketAddedAt(lyricsOf("[G] x4"), 5)
        assertEquals(1, bracket)
    }

    @Test
    fun `a mark removed leaves a chord row and no double space`() {
        val removed = ChordProRowTokens.withMarkRemoved(rowOf("[G] | [C] x2"), line = 1, mark = 0)
        assertEquals("[G] [C] x2", lineOf(removed))
        assertRow(listOf("G", "C", "|x2|"), removed)
        val last = ChordProRowTokens.withMarkRemoved(rowOf("[G] [C] x2"), line = 1, mark = 0)
        assertEquals("[G] [C]", lineOf(last))
        assertRow(listOf("G", "C"), last)
    }

    @Test
    fun `a chord removed from a marked row keeps its marks`() {
        val removed = ChordProLyricChords.withChordRemoved(rowOf("|: [G] [C] :|"), line = 1, bracket = 0)
        assertEquals("|: [C] :|", lineOf(removed))
        assertRow(listOf("||:|", "C", "|:||"), removed)
    }

    @Test
    fun `the last chord of a marked row taken out takes the row`() {
        assertEquals("{title: Song}\nSung words\n", ChordProLyricChords.withChordRemoved(rowOf("|: [G] :| x2"), line = 1, bracket = 0))
    }

    @Test
    fun `a line of words is never edited as a row`() {
        val text = rowOf("[G]Sung [C]words")
        assertEquals("[G]Sung words", lineOf(ChordProLyricChords.withChordRemoved(text, line = 1, bracket = 1)))
        assertEquals(text, ChordProRowTokens.withMarkMoved(text, line = 1, mark = 0, position = 0))
    }

    @Test
    fun `an annotation is a token like a chord`() {
        val added = ChordProRowTokens.withMarkAdded(rowOf("[G] [*let ring]"), line = 1, position = 99, mark = "x2")
        assertEquals("[G] [*let ring] x2", lineOf(added))
        assertTrue(ChordProParser.parseLyrics(lineOf(added)).chords[1].isAnnotation)
    }

    @Test
    fun `a repeat count keeps how it is written`() {
        assertEquals(2, ChordProRowTokens.repeatCountOf("(2x)"))
        assertEquals("(3x)", ChordProRowTokens.withRepeatCount("(2x)", 3))
        assertEquals("x5", ChordProRowTokens.withRepeatCount("x4", 5))
        assertNull(ChordProRowTokens.repeatCountOf("|:"))
    }
}
