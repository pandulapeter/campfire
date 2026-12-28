/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PastedLyricsTest {

    private val newSong = "{title: Song}\n\n{start_of_verse}\n\n{end_of_verse}\n"

    private fun lyricsPasted(text: String, block: Int, before: Int?, pasted: String, notation: ChordNotation = ChordNotation.STANDARD) =
        withLyricsPasted(text, block, before, pasted, notation)

    @Test
    fun `three stanzas pasted into a new song’s verse become three verses`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "One\nTwo\n\nThree\nFour\n\n\nFive\n")!!
        assertEquals(PastedAs.LYRICS, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nOne\nTwo\n{end_of_verse}\n\n{start_of_verse}\nThree\nFour\n{end_of_verse}\n\n" +
                "{start_of_verse}\nFive\n{end_of_verse}\n",
            pasted.text,
        )
    }

    @Test
    fun `the first stanza goes after the line pasted at and the rest after its part`() {
        val song = "{title: Song}\n\n{start_of_verse}\nA\nB\n{end_of_verse}\n\n{start_of_chorus}\nC\n{end_of_chorus}\n"
        val pasted = lyricsPasted(song, block = 0, before = 4, pasted = "x [y]\n\nz")!!
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nA\nx y\nB\n{end_of_verse}\n\n{start_of_verse}\nz\n{end_of_verse}\n\n" +
                "{start_of_chorus}\nC\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `a chord sheet pasted has its chords set into the words`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "G        C\nPaper boat on the river\nD\nDrifting\n")!!
        assertEquals(PastedAs.CHORD_SHEET, pasted.readAs)
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]Paper boa[C]t on the river\n[D]Drifting\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `bracketed chords on lines of their own over the words are pasted as written`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[G]     [C]\nPaper boat on the river\n[D]     [G]\nDrifting away\n")!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]     [C]\nPaper boat on the river\n[D]     [G]\nDrifting away\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `a chord sheet with headings brings its sections and leaves no empty verse`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[Verse 1]\nG       C\nPaper boat on the river\n\n[Chorus]\nC       G\nSing it loud and clear\n")!!
        assertEquals(PastedAs.CHORD_SHEET, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse: Verse 1}\n[G]Paper bo[C]at on the river\n{end_of_verse}\n\n" +
                "{start_of_chorus: Chorus}\n[C]Sing it [G]loud and clear\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `chordpro lines pasted keep their chords and are cut by stanzas`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[Am]There is a [C]house\n[D]In New Orleans\n\n[Am]They call the [C]Rising Sun\n")!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\n[Am]There is a [C]house\n[D]In New Orleans\n{end_of_verse}\n\n" +
                "{start_of_verse}\n[Am]They call the [C]Rising Sun\n{end_of_verse}\n",
            pasted.text,
        )
    }

    @Test
    fun `chordpro pasted with sections and comments brings them as written`() {
        val pasted = lyricsPasted(
            newSong,
            block = 0,
            before = null,
            pasted = "{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}\n\n{comment: Slowly}\n[D]Last line\n",
        )!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertTrue("{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}" in pasted.text, pasted.text)
        assertTrue("{comment: Slowly}" in pasted.text, pasted.text)
        assertTrue("[D]Last line" in pasted.text, pasted.text)
        assertFalse("{start_of_verse}\n\n{end_of_verse}" in pasted.text, pasted.text)
    }

    @Test
    fun `chordpro sections pasted into a part holding only a tab keep the tab`() {
        val riff = "{title: Riff}\n\n{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}\n"
        val pasted = lyricsPasted(riff, block = 0, before = null, pasted = "{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}\n")!!
        assertTrue("{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}" in pasted.text, pasted.text)
        assertTrue("{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}" in pasted.text, pasted.text)
    }

    @Test
    fun `a paste too long to convert is pasted as the words it is`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "G C\na b\n".repeat(100_000))!!
        assertEquals(PastedAs.LYRICS, pasted.readAs)
    }

    @Test
    fun `nothing but blank lines pastes nothing`() {
        assertEquals(null, lyricsPasted(newSong, block = 0, before = null, pasted = "\n \n"))
    }

    @Test
    fun `words pasted after a tab left open in a part with its own end line are all written`() {
        val open = "{start_of_verse}\nOne\n{start_of_tab}\ne|--1--|\n{end_of_verse}\n"
        val pasted = lyricsPasted(open, block = 0, before = 4, pasted = "Two\nThree\n\nFour")!!
        assertEquals("{start_of_verse}\nOne\n{start_of_tab}\ne|--1--|\n{end_of_tab}\nTwo\nThree\n{end_of_verse}\n\n{start_of_verse}\nFour\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `a comment pasted with no words is kept as written after the part and a header alone as words`() {
        val song = "{title: Song}\n\n{start_of_verse}\nA\n{end_of_verse}\n"
        assertEquals("{title: Song}\n\n{start_of_verse}\nA\n{end_of_verse}\n\n{comment: Softly}\n{comment: Twice}\n", lyricsPasted(song, block = 0, before = 4, pasted = "{comment: Softly}\n{comment: Twice}")!!.text)
        val pasted = lyricsPasted(song, block = 0, before = 4, pasted = "{title: Other}\n{artist: One}")!!
        assertEquals(listOf("A", "{title: Other}", "{artist: One}"), wordsOf(pasted.text))
    }

    @Test
    fun `words whose place is gone from the song go into a verse of their own`() {
        val song = "{start_of_verse}\nA\n{end_of_verse}\n"
        val written = "{start_of_verse}\nA\n{end_of_verse}\n\n{start_of_verse}\nx\ny\n{end_of_verse}\n"
        assertEquals("$written\n{start_of_verse}\nz\n{end_of_verse}\n", lyricsPasted(song, block = 3, before = 9, pasted = "x\ny\n\nz")!!.text)
        val typed = withWordsAdded(song, PendingLine(block = 0, before = 9), listOf("x", "y"), isChordPro = true)!!
        assertEquals(written, typed.text)
        assertEquals(listOf(5, 6), typed.lines)
        assertEquals(null, withWordsAdded(song, PendingLine(block = 0, before = 9), listOf(" "), isChordPro = true))
    }

    private fun wordsOf(text: String) = ChordProSongBlocks.blocksOf(text).flatMap { it.lines }.mapNotNull { it.lyrics?.text }

    @Test
    fun `the chords of lines pasted are read in the player’s notation as the Text pane reads them`() {
        listOf("[B]Paper [H7]boat\n[B]Drifting\n", "B     H7\nPaper boat\nB\nDrifting\n").forEach { pasted ->
            val read = lyricsPasted(newSong, block = 0, before = null, pasted = pasted, notation = ChordNotation.GERMAN)!!
            assertEquals("{title: Song}\n\n{start_of_verse}\n[Bb]Paper [B7]boat\n[Bb]Drifting\n{end_of_verse}\n", read.text)
        }
    }

    @Test
    fun `a page of stanzas pasted takes time in proportion to its length`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeInProportion(
            wholeSize = 64 * 16,
            inputOf = { size -> List(size) { "Line number $it of the page" }.joinToString("\n\n") },
            read = { pasted -> lyricsPasted(newSong, block = 0, before = null, pasted = pasted) },
        )
    }
}
