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
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProLyricChordsTest {

    private val song = "{title: Song}\r\n[G]Paper boat on the [C]river\r\nNo chords here\r\n"

    private fun lineOf(text: String, index: Int) = text.split("\r\n")[index]

    @Test
    fun `a chord renamed keeps its place and every other character`() {
        val renamed = ChordProLyricChords.withChordNamed(song, line = 1, bracket = 1, name = "Am7")
        assertEquals("{title: Song}\r\n[G]Paper boat on the [Am7]river\r\nNo chords here\r\n", renamed)
    }

    @Test
    fun `a chord removed leaves its words`() {
        assertEquals("Paper boat on the [C]river", lineOf(ChordProLyricChords.withChordRemoved(song, line = 1, bracket = 0), 1))
    }

    @Test
    fun `a chord moved stands before the character it lands on`() {
        assertEquals("[G]Paper [C]boat on the river", lineOf(ChordProLyricChords.withChordMoved(song, line = 1, bracket = 1, position = 6), 1))
        assertEquals("Paper [G]boat on the [C]river", lineOf(ChordProLyricChords.withChordMoved(song, line = 1, bracket = 0, position = 6), 1))
    }

    @Test
    fun `a chord moved past the line’s end stands at its end`() {
        assertEquals("[G]Paper boat on the river[C]", lineOf(ChordProLyricChords.withChordMoved(song, line = 1, bracket = 1, position = 99), 1))
    }

    @Test
    fun `a chord added stands before the character at its place`() {
        assertEquals("No [D]chords here", lineOf(ChordProLyricChords.withChordAdded(song, line = 2, position = 3, name = "D"), 2))
    }

    @Test
    fun `a chord added where another stands follows it`() {
        assertEquals("[G][D]Paper boat on the [C]river", lineOf(ChordProLyricChords.withChordAdded(song, line = 1, position = 0, name = "D"), 1))
    }

    @Test
    fun `a chord is set outside the markup that opens a word and never inside a tag`() {
        val marked = "<b>Bold</b> words\n"
        assertEquals("[E]<b>Bold</b> words", ChordProLyricChords.withChordAdded(marked, line = 0, position = 0, name = "E").lines()[0])
        assertEquals("<b>Bold</b> [E]words", ChordProLyricChords.withChordAdded(marked, line = 0, position = 5, name = "E").lines()[0])
    }

    @Test
    fun `a place read from the parsed line lands where the parser puts the chord`() {
        val marked = "<i>Soft</i> [Am]rain falls\n"
        val added = ChordProLyricChords.withChordAdded(marked, line = 0, position = 10, name = "F")
        val parsed = ChordProParser.parseLyrics(added.lines()[0])
        assertEquals(listOf(5 to "Am", 10 to "F"), parsed.chords.map { it.position to it.name })
    }

    @Test
    fun `a chord row’s marks are not chords to edit`() {
        val row = ChordProParser.parseLyrics("[G] [C] x4")
        assertEquals(1, ChordProLyricChords.bracketOf(row, 1))
        assertNull(ChordProLyricChords.bracketOf(row, row.chords.indexOfFirst { it.isMark }))
    }

    @Test
    fun `an edit naming no line or chord gives the text back`() {
        assertEquals(song, ChordProLyricChords.withChordRemoved(song, line = 9, bracket = 0))
        assertEquals(song, ChordProLyricChords.withChordNamed(song, line = 2, bracket = 0, name = "G"))
        assertEquals(song, ChordProLyricChords.withChordAdded(song, line = 2, position = 0, name = " ] "))
    }

    @Test
    fun `a chord added where another stands inside markup follows it`() {
        assertEquals("<i>[G][C]ooh</i>", ChordProLyricChords.withChordAdded("<i>[G]ooh</i>\n", line = 0, position = 0, name = "C").lines()[0])
        assertEquals("<b>Oh</b>[G][C]yeah", ChordProLyricChords.withChordAdded("<b>Oh</b>[G]yeah\n", line = 0, position = 2, name = "C").lines()[0])
    }

    @Test
    fun `the bracket a chord is added as is the one it is written as`() {
        val lines = listOf("<i>[G]ooh</i>", "<b>Oh</b>[G]yeah", "[G]Paper [C]boat", "<b>[Am]Bold</b> [*soft] words[D]", "&amp;[G] me", "[G] [C] x4", "שָׁלוֹם [Am]עולם", "👍🏽 [G]yes")
        lines.forEach { raw ->
            val lyrics = ChordProParser.parseLyrics(raw)
            (0..lyrics.text.length + 1).forEach { position ->
                val added = ChordProLyricChords.withChordAdded("$raw\n", line = 0, position = position, name = "X").lines()[0]
                val parsed = ChordProParser.parseLyrics(added)
                val bracket = ChordProLyricChords.bracketAddedAt(lyrics, position)
                val chord = parsed.chords.indices.first { ChordProLyricChords.bracketOf(parsed, it) == bracket }
                assertEquals("X", parsed.chords[chord].name, "$raw at $position: $added")
            }
        }
    }

    @Test
    fun `a chord steps one letter at a time and is found again past the chords it passes`() {
        val raw = "[G]Oh [C]my"
        val lyrics = ChordProParser.parseLyrics(raw)
        assertEquals(listOf(1, 2, 3, 4, 5, null), (0..5).map { ChordProLyricChords.letterStepOf(lyrics, it, isForward = true) })
        assertEquals(listOf(null, 0, 4), listOf(0, 1, 5).map { ChordProLyricChords.letterStepOf(lyrics, it, isForward = false) })
        assertEquals(4, ChordProLyricChords.letterStepOf(ChordProParser.parseLyrics("👍🏽!"), 0, isForward = true))
        (0..lyrics.text.length).forEach { position ->
            val moved = ChordProLyricChords.withChordMoved("$raw\n", line = 0, bracket = 0, position = position).lines()[0]
            val parsed = ChordProParser.parseLyrics(moved)
            val chord = ChordProLyricChords.bracketsOf(parsed).indexOf(ChordProLyricChords.bracketMovedTo(lyrics, bracket = 0, position = position))
            assertEquals("G", parsed.chords[chord].name, moved)
        }
    }

    @Test
    fun `a press within a letter of a word’s start is meant for it and one farther in for its own letter`() {
        val lyrics = ChordProParser.parseLyrics("One [G]for a summer")
        assertEquals(listOf(0, 0, 2), (0..2).map { ChordProLyricChords.pressedPlaceOf(lyrics, it) })
        // Where a chord stands at the start already, the letter pressed is the one meant.
        assertEquals(listOf(3, 4, 5), (3..5).map { ChordProLyricChords.pressedPlaceOf(lyrics, it) })
        assertEquals(listOf(8, 8, 8, 10, 10, 12), listOf(7, 8, 9, 10, 11, 12).map { ChordProLyricChords.pressedPlaceOf(lyrics, it) })
        assertEquals(lyrics.text.length, ChordProLyricChords.pressedPlaceOf(lyrics, lyrics.text.length))
    }

    @Test
    fun `a chord dropped on the space before a word is meant for the word and one dropped in it for its letter`() {
        val lyrics = ChordProParser.parseLyrics("It  all [G]goes")
        assertEquals(listOf(0, 1, 2, 4, 4, 5), (0..5).map { ChordProLyricChords.droppedPlaceOf(lyrics, it) })
        // A chord stands at the word's start already, so the space is the only place left for another.
        assertEquals(listOf(7, 8, lyrics.text.length), listOf(7, 8, lyrics.text.length).map { ChordProLyricChords.droppedPlaceOf(lyrics, it) })
    }

    @Test
    fun `a chord steps one word at a time and no further than the line’s words`() {
        val lyrics = ChordProParser.parseLyrics("[G]Paper  boat on[C]ward")
        assertEquals(7, ChordProLyricChords.wordStepOf(lyrics, 0, isForward = true))
        assertEquals(12, ChordProLyricChords.wordStepOf(lyrics, 7, isForward = true))
        assertEquals(12, ChordProLyricChords.wordStepOf(lyrics, 14, isForward = false))
        assertEquals(7, ChordProLyricChords.wordStepOf(lyrics, 12, isForward = false))
        assertEquals(0, ChordProLyricChords.wordStepOf(lyrics, 3, isForward = false))
        assertNull(ChordProLyricChords.wordStepOf(lyrics, 12, isForward = true))
        assertNull(ChordProLyricChords.wordStepOf(lyrics, 0, isForward = false))
    }

    @Test
    fun `every chord of one long line is placed and stepped in time that stays in proportion to the line`() =
        assertTakesTimeInProportion(wholeSize = 64 * 256, inputOf = { chords -> ChordProParser.parseLyrics("[C]la ".repeat(chords)) }) { lyrics ->
            ChordProLyricChords.bracketsOf(lyrics)
            lyrics.chords.forEach { chord -> listOf(false, true).forEach { ChordProLyricChords.wordStepOf(lyrics, chord.position, isForward = it) } }
        }

    @Test
    fun `a chord added after a bracket nothing closes leaves the words as they were`() {
        assertEquals("a &#91;Am b[F#m]", ChordProLyricChords.withChordAdded("a [Am b", line = 0, position = 7, name = "F#m"))
        listOf("a [Am b", "[", "[G]oh [la [la").forEach { raw ->
            val lyrics = ChordProParser.parseLyrics(raw)
            for (position in 0..lyrics.text.length) {
                val added = ChordProParser.parseLyrics(ChordProLyricChords.withChordAdded(raw, line = 0, position = position, name = "F#m"))
                assertEquals(lyrics.text, added.text, "$raw at $position")
                assertEquals(lyrics.chords.map { it.name } + "F#m", added.chords.map { it.name }.sortedBy { it == "F#m" }, "$raw at $position")
            }
        }
    }

    @Test
    fun `a line’s only chord removed takes the line with it rather than leaving a blank one`() {
        assertEquals("First words\nLast words", ChordProLyricChords.withChordRemoved("First words\n[G]\nLast words", line = 1, bracket = 0))
    }
}
