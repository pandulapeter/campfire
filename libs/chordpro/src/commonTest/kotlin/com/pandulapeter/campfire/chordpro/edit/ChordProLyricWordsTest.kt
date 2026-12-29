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
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProLyricWordsTest {

    private val song = "{title: Song}\r\n[G]Paper boat on the [C]river\r\nNo chords here\r\n"

    private fun lineOf(text: String, index: Int) = text.split("\r\n")[index]

    private fun typed(raw: String, start: Int, end: Int, words: String) = ChordProLyricWords.withWordsEdited("$raw\n", line = 0, ChordProLyricEdit(start, end, words)).removeSuffix("\n")

    @Test
    fun `a chord after the edit moves with the text and one before it stays`() {
        assertEquals(0, ChordProLyricWords.positionAfterEdit(0, start = 3, end = 3, inserted = 2))
        assertEquals(7, ChordProLyricWords.positionAfterEdit(5, start = 3, end = 3, inserted = 2))
        assertEquals(3, ChordProLyricWords.positionAfterEdit(5, start = 2, end = 4, inserted = 0))
    }

    @Test
    fun `words typed where a chord stands go before it`() {
        assertEquals(5, ChordProLyricWords.positionAfterEdit(3, start = 3, end = 3, inserted = 2))
        assertEquals("Big [G]Paper boat on the [C]river", lineOf(ChordProLyricWords.withWordsEdited(song, line = 1, ChordProLyricEdit(start = 0, end = 0, words = "Big ")), 1))
    }

    @Test
    fun `words typed after a chord stay after it`() {
        listOf("Oh [G]" to "Oh [G]my", "Oh [G]boat" to "Oh [G]myboat", "Oh [C][G]" to "Oh [C][G]my").forEach { (raw, expected) ->
            assertEquals(expected, ChordProLyricWords.withWordsEdited("$raw\n", line = 0, ChordProLyricEdit(start = 3, end = 3, words = "my", chordsBefore = 2)).removeSuffix("\n"))
            val edited = ChordProLyricWords.lyricsEdited(ChordProParser.parseLyrics(raw), ChordProLyricEdit(start = 3, end = 3, words = "my", chordsBefore = 2))
            assertEquals(ChordProParser.parseLyrics(expected), edited)
        }
    }

    @Test
    fun `a chord a mark is typed after stands before the letter the mark joins as it is read back`() {
        val edit = ChordProLyricEdit(start = 2, end = 2, words = "\u0301", chordsBefore = 1)
        val edited = ChordProLyricWords.lyricsEdited(ChordProParser.parseLyrics("Oh[G] my"), edit)
        assertEquals(ChordProParser.parseLyrics(ChordProLyricWords.withWordsEdited("Oh[G] my", line = 0, edit)), edited)
        assertEquals(1, edited.chords.single().position)
    }

    @Test
    fun `a chord whose letters are taken stays where they were`() {
        assertEquals(2, ChordProLyricWords.positionAfterEdit(3, start = 2, end = 5, inserted = 0))
        assertEquals(2, ChordProLyricWords.positionAfterEdit(2, start = 2, end = 5, inserted = 4))
        assertEquals("[G]Paper boat on [C]river", lineOf(ChordProLyricWords.withWordsEdited(song, line = 1, ChordProLyricEdit(start = 14, end = 18, words = "")), 1))
        assertEquals("a[G]XYd", typed("ab[G]cd", start = 1, end = 3, words = "XY"))
    }

    @Test
    fun `the words written keep every chord where the edit puts it`() {
        val raw = "[G]Paper boat on the [C]river [D]wide"
        listOf(Triple(0, 0, "Big "), Triple(6, 10, "ship"), Triple(18, 20, ""), Triple(27, 27, "s"), Triple(5, 25, "x")).forEach { (start, end, words) ->
            val before = ChordProParser.parseLyrics(raw)
            val expected = ChordProLyricWords.lyricsEdited(before, ChordProLyricEdit(start, end, words))
            val after = ChordProParser.parseLyrics(typed(raw, start, end, words))
            assertEquals(expected.text, after.text)
            assertEquals(expected.chords, after.chords)
        }
    }

    @Test
    fun `a line break typed splits the line and the chords after it go along`() {
        val split = ChordProLyricWords.withWordsEdited(song, line = 1, ChordProLyricEdit(start = 11, end = 11, words = "\n"))
        assertEquals("{title: Song}\r\n[G]Paper boat \r\non the [C]river\r\nNo chords here\r\n", split)
        assertEquals("[G]Paper \n[C]river", ChordProLyricWords.withWordsEdited("[G]Paper [C]river", line = 0, ChordProLyricEdit(start = 6, end = 6, words = "\n")))
    }

    @Test
    fun `a line joined to the one above is the split undone`() {
        val split = ChordProLyricWords.withWordsEdited(song, line = 1, ChordProLyricEdit(start = 11, end = 11, words = "\n"))
        assertEquals(song, ChordProLyricWords.withLineJoined(split, line = 2))
        assertEquals(song, ChordProLyricWords.withLineJoined(song, line = 0))
    }

    @Test
    fun `markup and character references are kept around the words typed`() {
        assertEquals("<b>Bold!</b> words", typed("<b>Bold</b> words", start = 4, end = 4, words = "!"))
        assertEquals("So <b>Bold</b> words", typed("<b>Bold</b> words", start = 0, end = 0, words = "So "))
        assertEquals("<b>Brave</b> words", typed("<b>Bold</b> words", start = 0, end = 4, words = "Brave"))
        assertEquals("Rock  Roll", typed("Rock &amp; Roll", start = 5, end = 6, words = ""))
    }

    @Test
    fun `the formatting moves with the words`() {
        val lyrics = ChordProParser.parseLyrics("So <b>bold</b>")
        val edited = ChordProLyricWords.lyricsEdited(lyrics, ChordProLyricEdit(start = 7, end = 7, words = "er"))
        assertEquals(listOf(ChordProLine.Lyrics.Formatting(3, 9, ChordProLine.Lyrics.Formatting.Style.BOLD)), edited.formatting)
        assertEquals(ChordProParser.parseLyrics(typed("So <b>bold</b>", start = 7, end = 7, words = "er")).formatting, edited.formatting)
    }

    @Test
    fun `a tag that writes text is taken when all it writes is`() {
        assertEquals("Helloworld", typed("Hello<br>world", start = 5, end = 6, words = ""))
        assertEquals("Hello earth", typed("Hello<br>world", start = 5, end = 11, words = " earth"))
        assertEquals("B major", typed("B<sym flat/> major", start = 1, end = 2, words = ""))
    }

    @Test
    fun `words typed over a tag that writes text read back as the parsed words edited`() {
        val raw = "Hello<br>world <sym flat/>[G]tune"
        listOf(Triple(5, 6, ""), Triple(5, 11, "earth"), Triple(12, 13, ""), Triple(4, 7, "x"), Triple(0, 13, "")).forEach { (start, end, words) ->
            val expected = ChordProLyricWords.lyricsEdited(ChordProParser.parseLyrics(raw), ChordProLyricEdit(start, end, words))
            val after = ChordProParser.parseLyrics(typed(raw, start, end, words))
            assertEquals(expected.text, after.text, "[$start, $end) $words")
            assertEquals(expected.chords, after.chords, "[$start, $end) $words")
        }
    }

    @Test
    fun `a line of chords alone is never joined onto the line above`() {
        val text = "{start_of_verse}\nOne\n[G] [C]\nTwo\n{end_of_verse}\n"
        assertEquals(text, ChordProLyricWords.withLineJoined(text, line = 2))
        assertEquals("{start_of_verse}\nOne\n[G] [C]Two\n{end_of_verse}\n", ChordProLyricWords.withLineJoined(text, line = 3))
    }

    @Test
    fun `a line joined across a stanza gap takes the gap alone`() {
        val text = "{start_of_verse}\r\nOne\r\n\r\nTwo\r\n{end_of_verse}"
        assertEquals("{start_of_verse}\r\nOne\r\nTwo\r\n{end_of_verse}", ChordProLyricWords.withLineJoined(text, line = 3))
    }

    @Test
    fun `a line is never joined onto a directive a comment or a tab or one going on in the next`() {
        listOf(
            "{start_of_verse}\nOne\n{end_of_verse}\n" to 1,
            "# note\nOne\n" to 1,
            "{start_of_tab}\ne|---|\nOne\n{end_of_tab}\n" to 2,
            "{start_of_verse}\nOne\n{comment: Soft}\n{end_of_verse}\n" to 2,
        ).forEach { (text, line) -> assertEquals(text, ChordProLyricWords.withLineJoined(text, line), text) }
    }

    private val continued = "{start_of_verse}\n[G]Paper boat \\\n    on the [C]river\nNext\n{end_of_verse}\n"

    @Test
    fun `a line written over several is written on one as it reads and any other text is given back`() {
        assertEquals("{start_of_verse}\n[G]Paper boat on the [C]river\nNext\n{end_of_verse}\n", ChordProLyricWords.withLineUnbroken(continued, 1))
        assertEquals(continued, ChordProLyricWords.withLineUnbroken(continued, 3))
        val tab = "{start_of_tab}\ne|---| \\\nB|---|\n{end_of_tab}\n"
        assertEquals(tab, ChordProLyricWords.withLineUnbroken(tab, 1))
    }

    @Test
    fun `a line written over several takes words typed chords added and moved and a move on one written line`() {
        val unbroken = ChordProLyricWords.withLineUnbroken(continued, 1)
        assertEquals("[G]Paper boat on the [C]river now", ChordProLyricWords.withWordsEdited(unbroken, 1, ChordProLyricEdit(23, 23, " now")).lines()[1])
        assertEquals("[G]Paper [D]boat on the [C]river", ChordProLyricChords.withChordAdded(unbroken, 1, 6, "D").lines()[1])
        assertEquals("[G]Paper boat on [C]the river", ChordProLyricChords.withChordMoved(unbroken, 1, 1, 14).lines()[1])
        assertEquals(
            "{start_of_verse}\nNext\n[G]Paper boat on the [C]river\n{end_of_verse}\n",
            ChordProBlockLines.withLineMoved(unbroken, block = 0, line = 0, isUp = false)?.text,
        )
    }

    @Test
    fun `the words of a range are found where they are written with the chords and tags among them`() {
        val text = "{title: Song}\r\n[G]Paper <i>boat</i> on the [C]river\r\n"
        val written = { start: Int, end: Int -> ChordProLyricWords.writtenRangeOf(text, line = 1, start, end)?.let { text.substring(it) } }
        assertEquals("Paper", written(0, 5))
        assertEquals("boat", written(6, 10))
        assertEquals("Paper <i>boat</i> on the [C]river", written(0, 100))
        assertEquals("<i>boat</i> on", written(5, 14))
    }

    @Test
    fun `a run the words cut at their edge is taken whole so that tags around them nest`() {
        val text = "Plain <b>words</b>\n"
        assertEquals("Plain <b>words</b>", ChordProLyricWords.writtenRangeOf(text, line = 0, start = 0, end = 100)?.let { text.substring(it) })
        assertEquals("<b>words</b> end", "Plain <b>words</b> end\n".let { t -> ChordProLyricWords.writtenRangeOf(t, 0, 6, 100)?.let { t.substring(it) } })
        assertEquals("words", ChordProLyricWords.writtenRangeOf(text, line = 0, start = 6, end = 11)?.let { text.substring(it) })
    }

    @Test
    fun `a range of spaces alone and a directive line have no written words`() {
        val text = "{title: Song}\nPaper boat\n"
        assertEquals(null, ChordProLyricWords.writtenRangeOf(text, line = 1, start = 5, end = 6))
        assertEquals(null, ChordProLyricWords.writtenRangeOf(text, line = 0, start = 0, end = 4))
    }

    @Test
    fun `a line joined to one written over several joins the line it reads as and keeps its strokes`() {
        val stroke = { at: Int -> "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\" path=\"0 0 9 9\"}" }
        val joined = ChordProLyricWords.lineJoined("${stroke(0)}\ngoing \\\n  on now \n${stroke(1)}\nnext words", line = 4)
        assertEquals("${stroke(0)}\n${stroke(14)}\ngoing on now next words", joined.text)
        assertEquals(listOf(2), joined.lines)
        // The later half of a line is on the line above already.
        assertEquals("going \\\non now", ChordProLyricWords.withLineJoined("going \\\non now", line = 1))
    }

    @Test
    fun `a bracket left open above keeps its words where the line joined to it closes one`() {
        val joined = ChordProLyricWords.withLineJoined("a [not closed \nwords [G]here", line = 1)
        assertEquals("a &#91;not closed words [G]here", joined)
        assertEquals("a [not closed words here", ChordProParser.parseLyrics(joined).text)
        assertEquals("a [not closed words", ChordProLyricWords.withLineJoined("a [not closed \nwords", line = 1))
    }
}
