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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockLinesTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}",
        "{start_of_verse: First \\",
        "  verse}",
        "[G]One \\",
        "  more",
        "",
        "[C]Two",
        "{end_of_verse}",
        "",
        "{comment: Chorus}",
        "[D]Sing",
        "",
        "Plain paragraph",
        "{start_of_bridge}",
        "",
        "{end_of_bridge}",
        "{chorus}",
    )

    private fun added(text: String, block: Int, at: Int, vararg lines: String, isChordPro: Boolean = false) =
        ChordProBlockLines.withLinesAdded(text, block, at, lines.toList(), isChordPro)

    @Test
    fun `a line added first goes right after a start line written over several`() {
        val edit = added(song, block = 0, at = 0, "Zero")!!
        assertEquals("Zero", edit.text.lines()[3])
        assertEquals(listOf(3), edit.lines)
        assertEquals(listOf("Zero", "One more", null, "Two"), ChordProSongBlocks.blocksOf(edit.text)[0].lines.map { it.lyrics?.text })
    }

    @Test
    fun `a line added after a continued line goes after its last written line`() {
        val edit = added(song, block = 0, at = 1, "Half")!!
        assertEquals(listOf("[G]One \\", "  more", "Half", ""), edit.text.lines().subList(3, 7))
        assertEquals(listOf(5), edit.lines)
    }

    @Test
    fun `a line added after a blank line opens the next stanza and one added last ends the block`() {
        assertEquals(listOf("", "New", "[C]Two"), added(song, block = 0, at = 2, "New")!!.text.lines().subList(5, 8))
        assertEquals(listOf("[C]Two", "Last", "{end_of_verse}"), added(song, block = 0, at = 3, "Last")!!.text.lines().subList(6, 9))
    }

    @Test
    fun `a line added first goes after a heading and before a paragraph`() {
        assertEquals(listOf("{comment: Chorus}", "Lead", "[D]Sing"), added(song, block = 1, at = 0, "Lead")!!.text.lines().subList(9, 12))
        assertEquals(listOf("", "Lead", "Plain paragraph"), added(song, block = 2, at = 0, "Lead")!!.text.lines().subList(11, 14))
    }

    @Test
    fun `lines added to an empty section are its first and take the place of its blank lines`() {
        val edit = added(song, block = 3, at = 0, "Bridge words", "", "", "Second stanza", "")!!
        assertEquals(listOf("{start_of_bridge}", "Bridge words", "", "Second stanza", "{end_of_bridge}", "{chorus}"), edit.text.lines().subList(13, 19))
        assertEquals(listOf(14, 16), edit.lines)
        assertEquals(listOf("Bridge words", null, "Second stanza"), ChordProSongBlocks.blocksOf(edit.text)[3].lines.map { it.lyrics?.text })
    }

    @Test
    fun `a paragraph is never cut by blank lines added to it`() {
        val edit = added(song, block = 2, at = 1, "Next\n\nAfter")!!
        assertEquals(listOf("Plain paragraph", "Next", "After", "{start_of_bridge}"), edit.text.lines().subList(12, 16))
        assertEquals(5, ChordProSongBlocks.blocksOf(edit.text).size)
    }

    @Test
    fun `ChordPro lines keep their chords and plain words are written as typed`() {
        assertEquals("[Am]Words [G]here", added(song, block = 0, at = 3, "[Am]Words [G]here", isChordPro = true)!!.text.lines()[7])
        assertEquals("Am Words here & &lt;b>", added(song, block = 0, at = 3, "[Am] Words here & <b>")!!.text.lines()[7])
        assertEquals("&#123;chorus}", added(song, block = 0, at = 3, "{chorus}", isChordPro = true)!!.text.lines()[7])
        assertEquals("&#35; not a comment", added(song, block = 0, at = 3, "# not a comment")!!.text.lines()[7])
    }

    @Test
    fun `right-to-left and emoji lines are written as given`() {
        assertEquals("שָׁלוֹם עולם 👍🏽", added(song, block = 0, at = 3, "שָׁלוֹם עולם 👍🏽")!!.text.lines()[7])
    }

    @Test
    fun `a file written with CRLF and no final line break keeps its endings`() {
        val crlf = song.trimEnd().replace("\n", "\r\n")
        val edit = added(crlf, block = 3, at = 0, "Words")!!
        assertEquals(crlf.replace("{start_of_bridge}\r\n\r\n", "{start_of_bridge}\r\nWords\r\n"), edit.text)
    }

    @Test
    fun `no line is added to a recall or to notation or out of range or of nothing`() {
        assertNull(added(song, block = 4, at = 0, "Words"))
        assertNull(added("{start_of_abc}\nX:1\n{end_of_abc}\n", block = 0, at = 0, "Words"))
        assertNull(added(song, block = 0, at = 4, "Words"))
        assertNull(added(song, block = 9, at = 0, "Words"))
        assertNull(added(song, block = 0, at = 0, " ", "\n"))
    }

    private fun removed(text: String, block: Int, line: Int) = ChordProBlockLines.withLineRemoved(text, block, line)?.text

    @Test
    fun `a line removed takes every written line of it and its chords`() {
        assertEquals(song.replace("[G]One \\\n  more\n", ""), removed(song, block = 0, line = 0))
        assertEquals(song.replace("[C]Two\n", ""), removed(song, block = 0, line = 2))
    }

    @Test
    fun `a stanza gap removed joins the stanzas`() {
        assertEquals(song.replace("  more\n\n[C]Two", "  more\n[C]Two"), removed(song, block = 0, line = 1))
        val gaps = text("{start_of_verse}", "One", "", "", "Two", "{end_of_verse}")
        assertEquals(text("{start_of_verse}", "One", "Two", "{end_of_verse}"), removed(gaps, block = 0, line = 1))
    }

    @Test
    fun `a paragraph’s only line removed takes the block with it but an environment’s leaves it empty`() {
        assertEquals(song.replace("\n\nPlain paragraph\n", "\n"), removed(song, block = 2, line = 0))
        assertEquals(text("{start_of_verse}", "{end_of_verse}"), removed(text("{start_of_verse}", "One", "{end_of_verse}"), block = 0, line = 0))
        assertEquals(text("{title: S}", ""), removed(text("{title: S}", "", "Only"), block = 0, line = 0))
    }

    @Test
    fun `a heading’s only line removed takes the heading with it`() {
        assertEquals(song.replace("{comment: Chorus}\n[D]Sing\n\n", ""), removed(song, block = 1, line = 0))
    }

    @Test
    fun `a line removed from a file written with CRLF and no final line break keeps its endings`() {
        val crlf = song.trimEnd().replace("\n", "\r\n")
        assertEquals(crlf.replace("[C]Two\r\n", ""), removed(crlf, block = 0, line = 2))
    }

    @Test
    fun `no line is removed from a recall or out of range`() {
        assertNull(removed(song, block = 4, line = 0))
        assertNull(removed(song, block = 0, line = 4))
        assertNull(removed(song, block = 3, line = 0))
    }
}
