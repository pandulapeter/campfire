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
