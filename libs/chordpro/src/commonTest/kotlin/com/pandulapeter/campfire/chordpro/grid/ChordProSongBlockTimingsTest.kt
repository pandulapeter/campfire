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
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProSongBlockTimingsTest {

    private val paragraphBeforeTempo = "{title: Song}\n{tempo: 90}\n\nLine one\n{tempo: 120}\n{start_of_chorus}\nChorus\n{end_of_chorus}\n"

    private val twoVerses = "{title: Song}\n{tempo: 90}\n\n{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_verse}\nTwo\n{end_of_verse}\n\n{start_of_chorus}\nThree\n{end_of_chorus}\n"

    @Test
    fun `a lyric part’s tempo set is a line of its own before it which the part after it does not take`() {
        val set = ChordProBlockTimings.withTempo(twoVerses, block = 1, tempo = "120", songTempo = "90")
        assertEquals(twoVerses.replace("\n\n{start_of_verse}\nTwo", "\n\n{tempo: 120}\n{start_of_verse}\nTwo").replace("\n\n{start_of_chorus}", "\n\n{tempo: 90}\n{start_of_chorus}"), set)
        assertEquals(GridSectionTiming(tempo = "120", time = null, hasOwnTempo = true, hasOwnTime = false, isOpening = false), ChordProBlockTimings.timingOf(set, block = 1))
        assertEquals("90", ChordProBlockTimings.timingOf(set, block = 2)?.tempo)
        assertEquals(twoVerses, ChordProBlockTimings.withTempo(set, block = 1, tempo = null, songTempo = "90"))
    }

    @Test
    fun `a lyric part’s tempo and time anywhere in its lead are its own and are cleared`() {
        val song = "{title: Song}\n{tempo: 96}\n{time: 4/4}\n\n{start_of_verse: A}\nOne\n{end_of_verse}\n\n" +
            "{tempo: 120}\n{time: 3/4}\n{key: A}\n{textcolour: red}\n{start_of_verse: B}\nTwo\n{end_of_verse}\n{textcolour}\n\n" +
            "{start_of_verse: C}\nThree\n{end_of_verse}\n"
        assertEquals(GridSectionTiming(tempo = "120", time = "3/4", hasOwnTempo = true, hasOwnTime = true, isOpening = false), ChordProBlockTimings.timingOf(song, block = 1))
        val set = ChordProBlockTimings.withTempo(song, block = 1, tempo = "140", songTempo = "96")
        val keptInC = song.replace("{start_of_verse: C}", "{tempo: 120}\n{start_of_verse: C}")
        assertEquals(keptInC.replace("{tempo: 120}\n{time: 3/4}", "{tempo: 140}\n{time: 3/4}"), set)
        val cleared = ChordProBlockTimings.withTempo(set, block = 1, tempo = null, songTempo = "96")
        assertEquals(keptInC.replace("{tempo: 120}\n{time: 3/4}", "{time: 3/4}"), cleared)
        assertEquals(GridSectionTiming(tempo = "96", time = "3/4", hasOwnTempo = false, hasOwnTime = true, isOpening = false), ChordProBlockTimings.timingOf(cleared, block = 1))
        assertEquals("120", ChordProBlockTimings.timingOf(cleared, block = 2)?.tempo)
    }

    @Test
    fun `the opening part’s time signature is the song’s and a later part’s keeps the rest in theirs`() {
        val opening = ChordProBlockTimings.withTime(twoVerses, block = 0, time = "3/4", songTime = "4/4")
        assertEquals(twoVerses.replace("{tempo: 90}\n", "{tempo: 90}\n{time: 3/4}\n"), opening)
        assertEquals(true, ChordProBlockTimings.timingOf(opening, block = 0)?.isOpening)
        val later = ChordProBlockTimings.withTime(twoVerses, block = 1, time = "6/8", songTime = "4/4")
        assertEquals("6/8", ChordProBlockTimings.timingOf(later, block = 1)?.time)
        assertEquals("4/4", ChordProBlockTimings.timingOf(later, block = 2)?.time)
        assertEquals("4/4", ChordProBlockTimings.timingOf(later, block = 0)?.time)
    }

    @Test
    fun `a paragraph ends before the tempo line of the block after it`() {
        val blocks = ChordProSongBlocks.blocksOf(paragraphBeforeTempo)
        assertEquals(3, blocks[0].lastLine)
        assertEquals(4, blocks[1].leadLine)
    }

    @Test
    fun `a block moved above a paragraph takes its own tempo and leaves the paragraph’s`() {
        val expected = "{title: Song}\n{tempo: 120}\n\n{start_of_chorus}\nChorus\n{end_of_chorus}\n{tempo: 90}\nLine one\n"
        assertEquals(expected, ChordProSongBlocks.withBlockMoved(paragraphBeforeTempo, block = 1, offset = -1))
        assertEquals(expected, ChordProSongBlocks.withBlockMoved(paragraphBeforeTempo, block = 0, offset = 1))
    }

    @Test
    fun `a paragraph duplicated leaves the tempo of the block after it alone`() {
        val copied = ChordProSongBlocks.withBlockDuplicated(paragraphBeforeTempo, block = 0)
        assertEquals("{title: Song}\n{tempo: 90}\n\nLine one\n\nLine one\n\n{tempo: 120}\n{start_of_chorus}\nChorus\n{end_of_chorus}\n", copied)
    }

    @Test
    fun `a paragraph renamed is closed before the tempo of the block after it`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(paragraphBeforeTempo, block = 0, environment = "verse", label = null)
        assertEquals("{title: Song}\n{tempo: 90}\n\n{start_of_verse}\nLine one\n{end_of_verse}\n{tempo: 120}\n{start_of_chorus}\nChorus\n{end_of_chorus}\n", renamed)
    }

    @Test
    fun `the same edits keep a file written with CRLF and no final line break`() {
        val crlf = paragraphBeforeTempo.trimEnd('\n').replace("\n", "\r\n")
        val expected = "{title: Song}\r\n{tempo: 120}\r\n\r\n{start_of_chorus}\r\nChorus\r\n{end_of_chorus}\r\n{tempo: 90}\r\nLine one"
        assertEquals(expected, ChordProSongBlocks.withBlockMoved(crlf, block = 1, offset = -1))
    }

    private val headerTempoBeforeFirst = "{title: Song}\n{tempo: 90}\n{start_of_verse}\nVerse\n{end_of_verse}\n\n{start_of_chorus}\nChorus\n{end_of_chorus}\n"

    @Test
    fun `the first block’s lead line is its own first line and never the header’s tempo`() {
        assertEquals(2, ChordProSongBlocks.blocksOf(headerTempoBeforeFirst)[0].leadLine)
    }

    @Test
    fun `the first block removed leaves the header’s tempo`() {
        assertEquals(
            "{title: Song}\n{tempo: 90}\n{start_of_chorus}\nChorus\n{end_of_chorus}\n",
            ChordProSongBlocks.withBlockRemoved(headerTempoBeforeFirst, block = 0),
        )
    }

    @Test
    fun `the first block moved down leaves the header’s tempo in the header`() {
        assertEquals(
            "{title: Song}\n{tempo: 90}\n{start_of_chorus}\nChorus\n{end_of_chorus}\n\n{start_of_verse}\nVerse\n{end_of_verse}\n",
            ChordProSongBlocks.withBlockMoved(headerTempoBeforeFirst, block = 0, offset = 1),
        )
    }

    @Test
    fun `the first block duplicated copies no header line`() {
        val copied = ChordProSongBlocks.withBlockDuplicated(headerTempoBeforeFirst, block = 0)
        assertEquals(1, copied.lines().count { it == "{tempo: 90}" })
        assertEquals(1, copied.lines().count { it == "{title: Song}" })
    }

    private val tempoChangedInFirst = "{title: Song}\n{tempo: 90}\n\n{start_of_verse}\nVerse\n{tempo: 120}\nMore verse\n{end_of_verse}\n\n" +
        "{start_of_chorus}\nChorus\n{end_of_chorus}\n"

    @Test
    fun `a block that comes to open the song takes the tempo it played at into the header`() {
        assertEquals(
            "{title: Song}\n{tempo: 120}\n\n{start_of_chorus}\nChorus\n{end_of_chorus}\n",
            ChordProSongBlocks.withBlockRemoved(tempoChangedInFirst, block = 0),
        )
    }

    @Test
    fun `a block moved to open the song plays at its own tempo and the one it passed at its own`() {
        assertEquals(
            "{title: Song}\n{tempo: 120}\n\n{start_of_chorus}\nChorus\n{end_of_chorus}\n\n" +
                "{tempo: 90}\n{start_of_verse}\nVerse\n{tempo: 120}\nMore verse\n{end_of_verse}\n",
            ChordProSongBlocks.withBlockMoved(tempoChangedInFirst, block = 1, offset = -1),
        )
    }

    @Test
    fun `a grid that comes to open the chart takes the tempo it played at into the header`() {
        val chart = "{title: Song}\n{tempo: 120}\n\n{start_of_grid: A}\n| G |\n{tempo: 90}\n| C |\n{end_of_grid}\n\n{start_of_grid: B}\n| D |\n{end_of_grid}\n"
        assertEquals(
            "{title: Song}\n{tempo: 90}\n\n{start_of_grid: B}\n| D |\n{end_of_grid}\n",
            ChordProGridSections.withSectionRemoved(chart, environment = 0),
        )
    }

    @Test
    fun `a part sung over a grid is set to a time signature its play takes`() {
        val text = ChordProPlaysTest.WALTZ_CHORUS
        val chorus = ChordProSongBlocks.blocksOf(text).lastIndex
        val set = ChordProBlockTimings.withTime(text, block = chorus, time = "3/4", songTime = "4/4")
        assertEquals("3/4", ChordProPlays.playsOf(ChordProParser.parse(set), player = null).single { it.sung != null }.time)
    }

    private val worded = "{title: Song}\n{tempo: Moderato}\n{time: free}\n\n" +
        listOf("A", "B", "C").joinToString("\n") { "{start_of_verse: $it}\nWords\n{end_of_verse}\n" }

    /** The tempo and the meter each block is heard in as the parser reads [text], 120 and 4/4 where none is in force. */
    private fun heard(text: String): List<String> {
        var timing = ChordProParser.parse(text).metadata.let { ChordProBlock.Timing(it.tempo, it.time) }
        return ChordProParser.parse(text).blocks.mapNotNull { block ->
            if (block is ChordProBlock.Timing) timing = block
            (block as? ChordProBlock.Section)?.let {
                "${it.label} ${ChordProTempo.parse(timing.tempo) ?: 120} ${(ChordProTime.parse(timing.time) ?: (4 to 4)).let { (beats, unit) -> "$beats/$unit" }}"
            }
        }
    }

    @Test
    fun `a block moved under a header the parser cannot read is given no line of it`() {
        val moved = ChordProSongBlocks.withBlockMoved(worded, block = 2, offset = -1)
        assertEquals(worded.lines().sorted(), moved.lines().sorted())
        assertEquals(listOf("A 120 4/4", "C 120 4/4", "B 120 4/4"), heard(moved))
    }

    @Test
    fun `a block set under a header the parser cannot read leaves the others as they were heard`() {
        val tempo = ChordProBlockTimings.withTempo(worded, block = 1, tempo = "100", songTempo = "120")
        val set = ChordProBlockTimings.withTime(tempo, block = 1, time = "3/4", songTime = "4/4")
        assertEquals(listOf("A 120 4/4", "B 100 3/4", "C 120 4/4"), heard(set))
        val cleared = ChordProBlockTimings.withTime(ChordProBlockTimings.withTempo(set, 1, null, songTempo = "120"), 1, null, songTime = "4/4")
        assertEquals(worded, cleared)
    }

    @Test
    fun `the opening block set gives the song its tempo beside the header’s own words`() {
        val set = ChordProBlockTimings.withTempo(worded, block = 0, tempo = "100", songTempo = "120")
        assertEquals(listOf("A 100 4/4", "B 100 4/4", "C 100 4/4"), heard(set))
        assertEquals(1, set.lines().count { it == "{tempo: Moderato}" })
    }
}
