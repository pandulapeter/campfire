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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetChordsBehindTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** A line of a page set in proportional type: [words] from the left edge, and [chords] at [x]. */
    private fun line(words: String, chords: String = "", x: Double = 300.0, size: Double = 10.0): ChordSheet.Line {
        fun spans(text: String, start: Double) = text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * size / 2, start + (index + 1) * size / 2, size = size) }
        return ChordSheet.Line(spans(words, 40.0) + spans(chords, x))
    }

    private fun page(vararg lines: ChordSheet.Line) = ChordSheet.Page(lines.toList())

    private val blank = ChordSheet.Line(emptyList())

    @Test
    fun `chords printed behind the words end their lines`() {
        val song = convert("The Mill\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\nI ever knew\n")

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G] [C]\nof every autumn [F]\nI ever knew" in song, song)
    }

    @Test
    fun `chords spelled out or in Latin are read behind the words too`() {
        val german = convert("The Mill\n\nThe river runs by           fis cis\nand carries leaves          A E\nof every autumn             fis\n")
        val latin = convert("The Mill\n\nThe river runs by           Do Sol\nand carries leaves          Re La\nof every autumn             Fa\n")

        assertTrue("runs by [F#m] [C#m]\nand carries leaves [A] [E]\nof every autumn [F#m]" in german, german)
        assertTrue("runs by [Do] [Sol]\nand carries leaves [Re] [La]\nof every autumn [Fa]" in latin, latin)
    }

    @Test
    fun `chords behind the words of a printed page end their lines`() {
        val song = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    page(
                        line("The Mill", size = 16.0),
                        blank,
                        line("The river runs by", "a e"),
                        line("and carries leaves", "C G C"),
                        line("of every single autumn as it goes down to the sea", "F"),
                        line("I ever knew", "C"),
                    ),
                ),
            ),
        ).single()

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G] [C]\n" in song, song)
        assertTrue("as it goes down to the sea [F]\nI ever knew [C]" in song, song)
    }

    @Test
    fun `chord rows over the words keep the chords beside a line as text`() {
        val song = convert("The Mill\n\nAm        C\nThe river runs by\nG         D\nand carries leaves          C\nAm        C\nof every autumn\nG         D\nI ever knew                 C\n")

        assertTrue("[G]and carrie[D]s leaves          C" in song, song)
    }

    @Test
    fun `a page whose chord row stands beside a lyric with more chords behind it keeps its rows`() {
        val song = convert("The Mill\n\nAm        C\nThe river runs by           Am\nG         D\nand carries leaves          C\nAm        C\nof every autumn             G\n")

        assertTrue("[Am]The river [C]runs by" in song, song)
    }

    @Test
    fun `syllables sung behind a gap are no chords`() {
        val text = convert("The Mill\n\ntra la la      la la la\nhey la la      la la\nhey my my      la la la la\nThe river runs by\n")

        assertFalse('[' in text, text)
    }

    @Test
    fun `an ordinary space before a name leaves it sung`() {
        val song = convert("The Mill\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\nand so do e\n")

        assertTrue("and so do e" in song, song)
    }

    @Test
    fun `a section’s name keeps the row behind it under it`() {
        val song = convert("The Mill\n\nIntro                       C G D\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertTrue("Intro}\n[C] [G] [D]" in song, song)
    }

    @Test
    fun `a line sung twice keeps its count behind its chords`() {
        val song = convert("The Mill\n\nThe river runs by           a e x2\nand carries leaves          (C G) C\nof every autumn             Fisz\n")

        assertTrue("The river runs by [a] [e] [*x2]\nand carries leaves [C] [G] [C]\nof every autumn [F#]" in song, song)
    }

    @Test
    fun `a book printing its chords behind the words needs one line of a song to say so`() {
        fun words(text: String) = line(text, "C G")
        val pages = List(6) { page ->
            page(*(listOf(line("The Mill of $page", size = 18.0), blank) + (if (page == 5) listOf(words("One lone line")) else List(4) { words("The river runs by") }) + line("without a chord")).toTypedArray())
        }
        val songs = ChordSheetConverter.convert(ChordSheet(pages))

        assertTrue("One lone line [C] [G]" in songs.last(), songs.last())
    }

    @Test
    fun `chords in brackets among the words stay where they are to the last one`() {
        val line = "      [B] The river [Em] runs by  [B]\n\n"
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n" + "      B                 Em\n\n".repeat(3) + line.repeat(4)), isPage = true).single()

        assertTrue("[B] The river [Em] runs by  [B]" in song, song)
    }

    @Test
    fun `bars drawn behind the words are left out of them`() {
        val song = convert("The Mill\n\nThe river runs by           | a | e |\nand carries leaves          | C | G |\nof every autumn             | F |\n")

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G]" in song, song)
    }

    @Test
    fun `one line ending in a chord’s name is sung`() {
        val song = convert("The Mill\n\nAm   C\nThe river runs by\n\nand carries leaves          C\n")

        assertTrue("and carries leaves          C" in song, song)
    }

    @Test
    fun `a title keeps its key off its own line`() {
        val song = convert("The Mill                    C\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertFalse("[C]The Mill" in song || "The Mill [C]" in song, song)
    }

    @Test
    fun `a paste is read with the chords behind its words`() {
        val text = ChordSheetConverter.convertFragment("Hello you               C\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertEquals("Hello you [C]\nThe river runs by [a] [e]\nand carries leaves [C] [G] [C]\nof every autumn [F]\n", text)
    }

    @Test
    fun `reading chords behind the words takes time in proportion to the song`() {
        assertTakesTimeInProportion(wholeSize = 200_000, inputOf = { size -> "The Mill\n\n" + "The river runs by           a e\n".repeat(size / 32) }) { convert(it) }
    }
}
