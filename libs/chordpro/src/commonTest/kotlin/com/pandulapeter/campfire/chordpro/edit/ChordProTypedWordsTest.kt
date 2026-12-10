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
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProTypedWordsTest {

    private val song = "{title: S}\n{start_of_verse}\n[G]Hello #world\n{end_of_verse}\n"

    /** The words of every lyric line of [text]'s sections, as the song reads them. */
    private fun sung(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().map { it.text }

    @Test
    fun `a line split before a hash sign stays a lyric line`() {
        val split = ChordProLyricWords.withWordsEdited(song, line = 2, start = 6, end = 6, words = "\n")
        assertEquals(listOf("Hello ", "#world"), sung(split))
        assertEquals(1, ChordProSongBlocks.blocksOf(split).size)
    }

    @Test
    fun `a line typed to start with a brace never becomes a directive or a recall`() {
        val typed = ChordProLyricWords.withWordsEdited(song, line = 2, start = 0, end = 13, words = "{chorus}")
        assertEquals(listOf("{chorus}"), sung(typed))
        assertEquals(0, ChordProParser.parse(typed).blocks.count { it is ChordProBlock.ChorusRecall })
    }

    @Test
    fun `a backslash typed at a line’s end never joins it with the next`() {
        val typed = ChordProLyricWords.withWordsEdited(song, line = 2, start = 13, end = 13, words = "\\")
        assertEquals(listOf("Hello #world\\"), sung(typed))
        assertEquals("{end_of_verse}", typed.lines()[3])
    }

    @Test
    fun `angle brackets and ampersands typed read back as themselves`() {
        listOf("<b>", "a<i>b</i>", "&amp;", "Rock & Roll", "&#35;", "<3", "x > y", "&lt;b&gt;").forEach { words ->
            val typed = ChordProLyricWords.withWordsEdited(song, line = 2, start = 6, end = 12, words = words)
            assertEquals(listOf("Hello $words"), sung(typed), words)
            assertEquals(emptyList(), ChordProParser.parseLyrics(typed.lines()[2]).formatting, words)
        }
    }

    /** [raw], a lyric line, with its words from [start] until [end] replaced by [words], as written. */
    private fun typed(raw: String, start: Int, end: Int, words: String) = ChordProLyricWords.withWordsEdited("$raw\n", line = 0, start, end, words).removeSuffix("\n")

    @Test
    fun `an ampersand or a less-than sign that starts nothing is written as itself`() {
        assertEquals("Rock & Roll", typed("", start = 0, end = 0, words = "Rock & Roll"))
        assertEquals("a < b", typed("", start = 0, end = 0, words = "a < b"))
        assertEquals("x > y &; &#; <3 </", typed("", start = 0, end = 0, words = "x > y &; &#; <3 </"))
    }

    @Test
    fun `an ampersand or a less-than sign that would start a reference or a tag is written as a reference`() {
        assertEquals("&lt;b>bold&lt;/b>", typed("", start = 0, end = 0, words = "<b>bold</b>"))
        assertEquals("&amp;amp;", typed("", start = 0, end = 0, words = "&amp;"))
        assertEquals("&amp;", ChordProParser.parseLyrics(typed("", start = 0, end = 0, words = "&amp;")).text)
    }

    @Test
    fun `a character typed before or after the line’s own text never makes a reference or a tag of the two`() {
        assertEquals("x &amp;amp; y", typed("x amp; y", start = 2, end = 2, words = "&"))
        assertEquals("x &lt;b> y", typed("x b> y", start = 2, end = 2, words = "<"))
        assertEquals("Rock &amp;amp;", typed("Rock &", start = 6, end = 6, words = "amp;"))
        assertEquals("a &lt;b>", typed("a <b", start = 4, end = 4, words = ">"))
        assertEquals("&amp;amp;", typed("&xamp;", start = 1, end = 2, words = ""))
        assertEquals("a & b &amp;amp;", typed("a & b &", start = 7, end = 7, words = "amp;"))
    }

    @Test
    fun `words typed in any order read back exactly as typed`() {
        val alphabet = "a &<>;#b"
        val random = Random(seed = 42)
        repeat(300) { round ->
            var raw = ""
            var expected = ""
            repeat(12) {
                val start = random.nextInt(expected.length + 1)
                val end = if (random.nextInt(4) == 0) random.nextInt(start, expected.length + 1) else start
                val words = (0 until random.nextInt(1, 5)).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
                raw = typed(raw, start, end, words)
                expected = expected.replaceRange(start, end, words)
                assertEquals(expected, ChordProParser.parseLyrics(raw).text, "round $round: $raw")
                assertEquals(emptyList(), ChordProParser.parseLyrics(raw).formatting, "round $round: $raw")
            }
        }
    }

    @Test
    fun `a tag completed by a later keystroke is no tag`() {
        val first = ChordProLyricWords.withWordsEdited(song, line = 2, start = 13, end = 13, words = " <")
        val second = ChordProLyricWords.withWordsEdited(first, line = 2, start = 15, end = 15, words = "b>")
        assertEquals(listOf("Hello #world <b>"), sung(second))
    }

    @Test
    fun `a line added holds words only and stays a lyric line`() {
        listOf("{chorus}", "# note", "end \\", "[Am]words", "<b>x</b>").forEach { words ->
            val added = ChordProLyricChords.withLineAdded(song, after = 2, words = words)
            assertEquals(listOf("Hello #world", words.filter { it != '[' && it != ']' }), sung(added), words)
            assertEquals("{end_of_verse}", added.lines()[4], words)
        }
    }

    @Test
    fun `right-to-left and emoji words are written as typed`() {
        val typed = ChordProLyricWords.withWordsEdited(song, line = 2, start = 6, end = 12, words = "שָׁלוֹם 👍🏽")
        assertEquals("[G]Hello שָׁלוֹם 👍🏽", typed.lines()[2])
    }

    @Test
    fun `a file written with CRLF keeps its line endings`() {
        val crlf = song.replace("\n", "\r\n")
        val split = ChordProLyricWords.withWordsEdited(crlf, line = 2, start = 6, end = 6, words = "\n")
        assertEquals("{title: S}\r\n{start_of_verse}\r\n[G]Hello \r\n&#35;world\r\n{end_of_verse}\r\n", split)
    }
}
