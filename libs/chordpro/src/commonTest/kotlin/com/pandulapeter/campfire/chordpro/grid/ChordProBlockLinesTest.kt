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

    /** [lines] added right after the line before the block's line [at], first where that is 0. */
    private fun added(text: String, block: Int, at: Int, vararg lines: String, isChordPro: Boolean = false): SongBlockEdit? {
        val before = if (at == 0) null else ChordProSongBlocks.blocksOf(text).getOrNull(block)?.lines?.getOrNull(at - 1)?.let { it.lastLine + 1 } ?: Int.MAX_VALUE
        return ChordProBlockLines.withLinesAdded(text, block, before, lines.toList(), isChordPro)
    }

    @Test
    fun `a line duplicated stands with its chords and every written line of it right after itself`() {
        val copied = ChordProBlockLines.withLineDuplicated(song, block = 0, line = 0)!!
        assertEquals(song.replace("[G]One \\\n  more\n", "[G]One \\\n  more\n[G]One \\\n  more\n"), copied.text)
        assertEquals(listOf(5), copied.lines)
        assertEquals(ChordProBlockLines.withLineRemoved(copied.text, block = 0, line = 1)!!.text, song)
        val lastLine = "[Am]One\n[C]Two"
        assertEquals("[Am]One\n[C]Two\n[C]Two", ChordProBlockLines.withLineDuplicated(lastLine, block = 0, line = 1)!!.text)
        assertNull(ChordProBlockLines.withLineDuplicated(song, block = 0, line = 9))
    }

    @Test
    fun `a line taken out and written again where it stood leaves the text as it was whatever stands beside it`() {
        val tab = "{start_of_tab}\ne|--1--|\n{end_of_tab}"
        val items = listOf(tab, "{comment: Softly}", "# A note", "{image: a.png}", "{transpose: 2}", "{start_of_grid}\n| G |\n{end_of_grid}")
        val parts = items.flatMap { item ->
            listOf("$item\nOne", "$item\nOne\nTwo", "One\n$item\nTwo", "One\n$item", "One\n\n$item\nTwo\n\nThree").map { "{start_of_verse}\n$it\n{end_of_verse}" }
        } + items.flatMap { listOf("$it\nOne\nTwo", "One\n$it\nTwo") } + "$tab\nOne" + "One\n$tab"
        parts.forEach { part ->
            listOf("{title: S}\n\n$part", "{title: S}\n\n$part\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n").forEach { song ->
                val blocks = ChordProSongBlocks.blocksOf(song)
                blocks.forEachIndexed { block, written ->
                    written.lines.forEachIndexed { index, line ->
                        val words = line.lyrics?.text ?: return@forEachIndexed
                        val taken = ChordProBlockLines.withLineRemoved(song, block, index)!!
                        // A paragraph goes with its only line.
                        if (ChordProSongBlocks.blocksOf(taken.text).size < blocks.size) return@forEachIndexed
                        assertEquals(song, ChordProBlockLines.withLinesAdded(taken.text, block, taken.lines.single(), listOf(words), isChordPro = false)?.text, "$words of $song")
                    }
                }
            }
        }
    }

    @Test
    fun `the last line of a verse with no end taken out can be written again`() {
        listOf("{start_of_verse}\nOne\n\nTwo\n" to "{start_of_verse}\nOne\n\nNew\n", "{start_of_verse}\nOne\n\nTwo" to "{start_of_verse}\nOne\nNew\n").forEach { (song, expected) ->
            val taken = ChordProBlockLines.withLineRemoved(song, block = 0, line = 2)!!
            assertEquals(expected, ChordProBlockLines.withLinesAdded(taken.text, block = 0, taken.lines.single(), listOf("New"), isChordPro = false)?.text)
        }
    }

    @Test
    fun `no line is added inside what a part holds`() {
        val verse = text("{start_of_verse}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "{end_of_verse}")
        assertEquals(listOf(1, 2, 5), (0..6).filter { ChordProBlockLines.withLinesAdded(verse, block = 0, before = it, listOf("Two"), isChordPro = false) != null })
    }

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
    fun `a paragraph’s only line removed leaves everything else written with it`() {
        val tab = "{start_of_tab}\ne|--1--|\n{end_of_tab}"
        val others = listOf(tab, "{image: score.png}", "{comment: Slowly, watch the singer}", "# My note", "{transpose: 2}", "{define: G frets 3 2 0 0 0 3}")
        val first = "{title: S}\n\n{start_of_verse}\nOne\n{end_of_verse}"
        val last = "{start_of_verse}\nTwo\n{end_of_verse}\n"
        others.forEach { other ->
            listOf("\n", "\r\n").forEach { lineBreak ->
                fun check(before: String, after: String, block: Int = 1) = assertEquals(
                    "$first\n\n$after\n\n$last".replace("\n", lineBreak),
                    removed("$first\n\n$before\n\n$last".replace("\n", lineBreak), block = block, line = 0),
                )
                check(before = "$other\nWords", after = other)
                // A tab with a blank line after it is a part of its own.
                check(before = "$other\n\nWords", after = other, block = if (other == tab) 2 else 1)
                // A `#` line ending a paragraph is the next part's, so the paragraph goes with its blank line and the note stays.
                if (!other.startsWith("#")) check(before = "Words\n$other", after = other)
                check(before = "$other\nWords\n$tab", after = "$other\n$tab")
            }
        }
    }

    @Test
    fun `a paragraph’s only line removed leaves the note written under it`() {
        assertEquals(
            text("{start_of_verse}", "One", "{end_of_verse}", "# My note", "", "{start_of_verse}", "Two", "{end_of_verse}"),
            removed(text("{start_of_verse}", "One", "{end_of_verse}", "", "Words", "# My note", "", "{start_of_verse}", "Two", "{end_of_verse}"), block = 1, line = 0),
        )
    }

    @Test
    fun `the only line of the song’s last paragraph removed leaves what stands around it`() {
        assertEquals(
            text("{start_of_verse}", "One", "{end_of_verse}", "", "{image: a.png}", "", "# The end"),
            removed(text("{start_of_verse}", "One", "{end_of_verse}", "", "{image: a.png}", "", "Words", "", "# The end"), block = 1, line = 0),
        )
    }

    @Test
    fun `a heading’s only line removed leaves the heading to the tab under it`() {
        assertEquals(
            text("{comment: Chorus}", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "", "Words"),
            removed(text("{comment: Chorus}", "Sing", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "", "Words"), block = 0, line = 0),
        )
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

    private fun moved(text: String, block: Int, line: Int, isUp: Boolean) = ChordProBlockLines.withLineMoved(text, block, line, isUp)

    private val stanzas = text(
        "{start_of_verse}", // 0
        "[G]One", // 1
        "[C]Two", // 2
        "{comment: Softly}", // 3
        "", // 4
        "[D]Three", // 5
        "{end_of_verse}", // 6
        "", // 7
        "{start_of_chorus}", // 8
        "[A]Four", // 9
        "{end_of_chorus}", // 10
    )

    @Test
    fun `a line moved within its stanza passes its neighbour with its chords and leaves a comment where it stands`() {
        val edit = moved(stanzas, block = 0, line = 1, isUp = true)!!
        assertEquals(text("{start_of_verse}", "[C]Two", "[G]One", "{comment: Softly}", "", "[D]Three", "{end_of_verse}", "", "{start_of_chorus}", "[A]Four", "{end_of_chorus}"), edit.text)
        assertEquals(listOf(1), edit.lines)
        assertEquals(stanzas, moved(edit.text, block = 0, line = 0, isUp = false)!!.text)
    }

    @Test
    fun `a line moved within its stanza swaps with its neighbour and leaves what stands between them`() {
        listOf("{chordcolour: blue}", "{comment: Gently here}").forEach { between ->
            val song = text("{start_of_verse}", "[A]Faster", between, "[A]Blue", "{chordcolour}", "{end_of_verse}")
            val down = moved(song, block = 0, line = 0, isUp = false)!!
            assertEquals(text("{start_of_verse}", "[A]Blue", between, "[A]Faster", "{chordcolour}", "{end_of_verse}"), down.text)
            assertEquals(listOf(3), down.lines)
            val up = moved(down.text, block = 0, line = 1, isUp = true)!!
            assertEquals(song, up.text)
            assertEquals(listOf(1), up.lines)
        }
        val continued = text("{start_of_verse}", "[A]Faster \\", "  still", "{comment: Gently here}", "[A]Blue", "{end_of_verse}")
        val down = moved(continued, block = 0, line = 0, isUp = false)!!
        assertEquals(text("{start_of_verse}", "[A]Blue", "{comment: Gently here}", "[A]Faster \\", "  still", "{end_of_verse}"), down.text)
        assertEquals(listOf(3), down.lines)
        val up = moved(down.text, block = 0, line = 1, isUp = true)!!
        assertEquals(continued, up.text)
        assertEquals(listOf(1), up.lines)
    }

    @Test
    fun `a line at a stanza’s edge crosses the gap and one alone in its stanza takes the gap with it`() {
        val down = moved(stanzas, block = 0, line = 1, isUp = false)!!
        assertEquals(listOf("[G]One", "{comment: Softly}", "", "[C]Two", "[D]Three"), down.text.lines().subList(1, 6))
        assertEquals(listOf(4), down.lines)
        val alone = moved(stanzas, block = 0, line = 3, isUp = true)!!
        assertEquals(listOf("[G]One", "[C]Two", "[D]Three", "{comment: Softly}", "{end_of_verse}"), alone.text.lines().subList(1, 6))
        assertEquals(listOf("One", "Two", "Three"), ChordProSongBlocks.blocksOf(alone.text)[0].lines.map { it.lyrics?.text })
    }

    @Test
    fun `a line at a part’s edge moves into the part beside it and back`() {
        val up = moved(stanzas, block = 1, line = 0, isUp = true)!!
        val blocks = ChordProSongBlocks.blocksOf(up.text)
        assertEquals(listOf("One", "Two", null, "Three", "Four"), blocks[0].lines.map { it.lyrics?.text })
        assertEquals(emptyList(), blocks[1].lines)
        assertEquals(listOf(up.text.lines().indexOf("[A]Four")), up.lines)
        val back = moved(up.text, block = 0, line = 4, isUp = false)!!
        assertEquals(stanzas, back.text)
    }

    @Test
    fun `a line moves past a recall and a grid into the next part typed into`() {
        val song = text("{start_of_verse}", "One", "{end_of_verse}", "", "{chorus}", "", "{start_of_grid}", "| G |", "{end_of_grid}", "", "Two")
        val edit = moved(song, block = 0, line = 0, isUp = false)!!
        assertEquals(listOf("One", "Two"), ChordProSongBlocks.blocksOf(edit.text).last().lines.map { it.lyrics?.text })
        assertEquals(text("{start_of_verse}", "{end_of_verse}", "", "{chorus}", "", "{start_of_grid}", "| G |", "{end_of_grid}", "", "One", "Two"), edit.text)
    }

    @Test
    fun `a paragraph’s only line moved away leaves no blank line behind`() {
        val song = text("One", "", "Two", "", "{start_of_verse}", "Three", "{end_of_verse}")
        assertEquals(text("One", "Two", "", "{start_of_verse}", "Three", "{end_of_verse}"), moved(song, block = 1, line = 0, isUp = true)!!.text)
    }

    @Test
    fun `nothing moves past the song’s first or last line or a blank line`() {
        assertNull(moved(stanzas, block = 0, line = 0, isUp = true))
        assertNull(moved(stanzas, block = 1, line = 0, isUp = false))
        assertNull(moved(stanzas, block = 0, line = 2, isUp = true))
    }

    private val gridded = text(
        "{start_of_verse}", // 0
        "[G]One", // 1
        "{end_of_verse}", // 2
        "", // 3
        "{start_of_grid: Solo}", // 4
        "| G | C |", // 5
        "{end_of_grid}", // 6
        "[G]Sung over", // 7
        "{comment: Softly}", // 8
        "", // 9
        "{start_of_chorus}", // 10
        "[A]Two", // 11
        "{end_of_chorus}", // 12
    )

    @Test
    fun `a line added to a part holding a grid goes under its bars and never inside them`() {
        assertEquals(listOf("[G]Sung over", "Under"), added(gridded, block = 1, at = 1, "Under")!!.text.lines().subList(7, 9))
        assertEquals(listOf("{end_of_grid}", "First", "[G]Sung over"), added(gridded, block = 1, at = 0, "First")!!.text.lines().subList(6, 9))
        val bare = text("{start_of_grid}", "| G |", "{end_of_grid}")
        val edit = added(bare, block = 0, at = 0, "Words")!!
        assertEquals(text("{start_of_grid}", "| G |", "{end_of_grid}", "Words"), edit.text)
        assertEquals(listOf("Words"), ChordProSongBlocks.blocksOf(edit.text).single().lines.map { it.lyrics?.text })
    }

    @Test
    fun `the only line of a part holding a grid removed leaves the grid`() {
        val edit = removed(gridded, block = 1, line = 0)!!
        assertEquals(gridded.replace("[G]Sung over\n", ""), edit)
        assertEquals(listOf(0), ChordProSongBlocks.blocksOf(edit)[1].grids)
    }

    @Test
    fun `a line moves into and out of a part holding a grid under its bars`() {
        val down = moved(gridded, block = 0, line = 0, isUp = false)!!
        assertEquals(listOf("{end_of_grid}", "[G]One", "[G]Sung over"), down.text.lines().subList(5, 8))
        assertEquals(listOf(6), down.lines)
        assertEquals(gridded, moved(down.text, block = 1, line = 0, isUp = true)!!.text)
        val up = moved(gridded, block = 2, line = 0, isUp = true)!!
        assertEquals(listOf("[G]Sung over", "[A]Two", "{comment: Softly}"), up.text.lines().subList(7, 10))
    }

    @Test
    fun `a line typed after a tab left open is words and never one of its strings`() {
        val open = "One\n{start_of_tab}\ne|--1--|\n"
        val added = ChordProBlockLines.withLinesAdded(open, block = 0, before = 3, listOf("Two"), isChordPro = false)!!
        assertEquals("One\n{start_of_tab}\ne|--1--|\n{end_of_tab}\nTwo\n", added.text)
        assertEquals(listOf(4), added.lines)
    }

    @Test
    fun `a line added after a tab or grid left open in a section with its own end line closes it and is written`() {
        listOf("tab" to "e|--1--|", "grid" to "| Am |").forEach { (run, row) ->
            val open = text("{start_of_verse}", "One", "{start_of_$run}", row, "{end_of_verse}")
            val place = ChordProSongBlocks.blocksOf(open).single().contents.last().lastLine + 1
            val added = ChordProBlockLines.withLinesAdded(open, block = 0, before = place, listOf("Two"), isChordPro = false)!!
            assertEquals(text("{start_of_verse}", "One", "{start_of_$run}", row, "{end_of_$run}", "Two", "{end_of_verse}"), added.text)
            assertEquals(listOf(5), added.lines)
        }
    }

    @Test
    fun `a line added at the end of a verse left open goes after the end line of the tab it ends in`() {
        val open = text("{start_of_verse}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}")
        val place = ChordProSongBlocks.blocksOf(open).single().contents.last().lastLine + 1
        val added = ChordProBlockLines.withLinesAdded(open, block = 0, before = place, listOf("Two"), isChordPro = false)!!
        assertEquals(text("{start_of_verse}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "Two"), added.text)
    }

    @Test
    fun `no line is added between the strings of a tab a comment interrupts`() {
        val open = text("{start_of_verse}", "{start_of_tab}", "e|--1--|", "{comment: Softly}", "B|--1--|", "{end_of_verse}")
        assertNull(ChordProBlockLines.withLinesAdded(open, block = 0, before = 4, listOf("Two"), isChordPro = false))
    }
}
