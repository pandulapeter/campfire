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

import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change.Setting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProBlockChangesTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}", // 0
        "{tempo: 100}", // 1
        "", // 2
        "{start_of_verse}", // 3
        "[G]First", // 4
        "  {tempo-guitar: 90}", // 5
        "{transpose: +2}", // 6
        "{key: G}", // 7
        "{textcolour: red}", // 8
        "[C]Second", // 9
        "{textcolor}", // 10
        "{tempo: fast}", // 11
        "{chordcolour: blue}", // 12
        "Third", // 13
        "{end_of_verse}", // 14
    )

    private fun changesOf(text: String) = ChordProSongBlocks.blocksOf(text).flatMap { it.contents }.filterIsInstance<Change>()

    @Test
    fun `a change the app can read is one of its own and one it cannot is shown as written`() {
        val changes = changesOf(song)
        assertEquals(
            listOf(
                Change(Setting.TEMPO, "90", 5, 5, "guitar"),
                Change(Setting.KEY_CHANGE, "+2", 6, 6),
                Change(Setting.KEY, "G", 7, 7),
                Change(Setting.TEXT_COLOR, "red", 8, 8),
                Change(Setting.TEXT_COLOR, "", 10, 10),
                Change(Setting.CHORD_COLOR, "blue", 12, 12),
            ),
            changes,
        )
        val unread = ChordProSongBlocks.blocksOf(song).single().contents.filterIsInstance<SongBlockContent.Other>().single()
        assertEquals(11, unread.line)
    }

    @Test
    fun `a change written keeps its directive as written its selector and indent`() {
        val tempo = changesOf(song).first()
        assertEquals(song.replace("  {tempo-guitar: 90}", "  {tempo-guitar: 96}"), ChordProBlockChanges.withChangeWritten(song, tempo, "96"))
        val colorEnd = changesOf(song).first { it.line == 10 }
        assertEquals(song.replace("{textcolor}", "{textcolor: green}"), ChordProBlockChanges.withChangeWritten(song, colorEnd, "green"))
        val color = changesOf(song).first { it.line == 8 }
        assertEquals(song.replace("{textcolour: red}", "{textcolour}"), ChordProBlockChanges.withChangeWritten(song, color, ""))
    }

    @Test
    fun `a value the change cannot take writes nothing`() {
        val tempo = changesOf(song).first()
        assertNull(ChordProBlockChanges.withChangeWritten(song, tempo, "fast"))
        assertNull(ChordProBlockChanges.withChangeWritten(song, tempo.copy(line = 4, lastLine = 4), "96"))
    }

    @Test
    fun `a change added after a line takes the value in force there`() {
        val plain = text("{title: Song}", "{tempo: 100}", "{time: 3/4}", "", "{start_of_verse}", "[G]First", "Second", "{end_of_verse}")
        val tempo = ChordProBlockChanges.withChangeAdded(plain, block = 0, after = 0, Setting.TEMPO, songValue = "120")!!
        assertEquals(listOf(6), tempo.lines)
        assertEquals(Change(Setting.TEMPO, "100", 6, 6), changesOf(tempo.text).single())
        val time = ChordProBlockChanges.withChangeAdded(plain, block = 0, after = 1, Setting.TIME, songValue = "4/4")!!
        assertEquals(Change(Setting.TIME, "3/4", 7, 7), changesOf(time.text).single())
        val key = ChordProBlockChanges.withChangeAdded(plain, block = 0, after = 0, Setting.KEY_CHANGE, songValue = "0")!!
        assertEquals(Change(Setting.KEY_CHANGE, "+1", 6, 6), changesOf(key.text).single())
        val again = ChordProBlockChanges.withChangeAdded(key.text, block = 0, after = 1, Setting.KEY_CHANGE, songValue = "0")!!
        assertEquals("+2", changesOf(again.text).last().value)
    }

    @Test
    fun `a song naming no tempo takes the one given`() {
        val plain = text("{title: Song}", "", "{start_of_verse}", "First", "{end_of_verse}")
        val added = ChordProBlockChanges.withChangeAdded(plain, block = 0, after = 0, Setting.TEMPO, songValue = "120")!!
        assertEquals("120", changesOf(added.text).single().value)
        assertNull(ChordProBlockChanges.withChangeAdded(plain, block = 0, after = 0, Setting.KEY, songValue = "G"))
    }

    @Test
    fun `a key steps a semitone at a time and a key change counts its semitones`() {
        assertEquals("G#", ChordProBlockChanges.keyStepped("G", 1).replace("Ab", "G#"))
        assertEquals("F#m", ChordProBlockChanges.keyStepped("Gm", -1).replace("Gbm", "F#m"))
        assertEquals("+3", ChordProBlockChanges.semitonesValueOf(3))
        assertEquals("-1", ChordProBlockChanges.semitonesValueOf(-1))
        assertEquals(2, ChordProBlockChanges.semitonesOf("+2"))
    }

    @Test
    fun `a block line is drawn in the colours in force where it stands across blocks`() {
        val colored = text("{title: Song}", "", "{textcolour: red}", "{chordcolour: blue}", "[G]First", "", "{textcolour}", "[C]Second")
        val lines = ChordProSongBlocks.blocksOf(colored).flatMap { it.lines }.mapNotNull { it.lyrics }
        assertTrue(lines.first().color != null)
        assertTrue(lines.first().chords.single().color != null)
        assertNull(lines.last().color)
        assertTrue(lines.last().chords.single().color != null)
    }

    @Test
    fun `every block timing is read in one pass`() {
        val timed = text("{title: Song}", "{tempo: 100}", "", "Verse", "", "{tempo: 80}", "{time: 3/4}", "Bridge", "", "Outro")
        val all = ChordProBlockTimings.timingsOf(timed)
        assertEquals(3, all.size)
        assertEquals(listOf("100", "80", "80"), all.map { it.tempo })
        assertEquals(listOf(false, true, false), all.map { it.hasOwnTempo && it.hasOwnTime })
    }

    @Test
    fun `a tempo added after the last line of a part with no end line is its change`() {
        val bridge = text("{title: Song}", "", "{start_of_verse}", "One", "{end_of_verse}", "", "{start_of_bridge}", "[F]Never")
        val paragraph = text("{title: Song}", "", "Para one", "Para two", "", "{start_of_verse}", "Three", "{end_of_verse}")
        val inBridge = ChordProBlockChanges.withChangeAdded(bridge, block = 1, after = 0, Setting.TEMPO, songValue = "96")!!
        val inParagraph = ChordProBlockChanges.withChangeAdded(paragraph, block = 0, after = 1, Setting.TEMPO, songValue = "96")!!
        listOf(inBridge to 1, inParagraph to 0).forEach { (edit, block) ->
            val line = edit.lines.single()
            assertEquals(listOf(Change(Setting.TEMPO, "96", line, line)), ChordProSongBlocks.blocksOf(edit.text)[block].contents.filterIsInstance<Change>())
        }
        assertEquals(false, ChordProBlockTimings.timingsOf(inParagraph.text)[1].hasOwnTempo)
    }

    @Test
    fun `lines coloured are wrapped in the colour and its end as the Shortcuts write them`() {
        val edit = ChordProBlockChanges.withLinesColored(text("A", "B", "C"), 1..1, Setting.TEXT_COLOR, "red")
        assertEquals(text("A", "{textcolour: red}", "B", "{textcolour}", "C"), edit?.text)
        assertEquals(listOf(2), edit?.lines)
        assertEquals(text("{chordcolour: blue}", "A", "{chordcolour}"), ChordProBlockChanges.withLinesColored(text("A"), 0..0, Setting.CHORD_COLOR, "blue")?.text)
    }

    @Test
    fun `a line already between a colour and its end takes the new colour in place`() {
        val edit = ChordProBlockChanges.withLinesColored(text("{textcolor: red}", "B", "{textcolour}"), 1..1, Setting.TEXT_COLOR, "blue")
        assertEquals(text("{textcolor: blue}", "B", "{textcolour}"), edit?.text)
        assertEquals(listOf(1), edit?.lines)
    }

    @Test
    fun `a line coloured inside a coloured stretch gives the lines after it their colour back`() {
        val song = text("{textcolour: red}", "A", "B", "C", "{textcolour}")
        val edit = ChordProBlockChanges.withLinesColored(song, 2..2, Setting.TEXT_COLOR, "blue")
        assertEquals(text("{textcolour: red}", "A", "{textcolour: blue}", "B", "{textcolour: red}", "C", "{textcolour}"), edit?.text)
        assertEquals(listOf(3), edit?.lines)
        val again = ChordProBlockChanges.withLinesColored(edit!!.text, 3..3, Setting.TEXT_COLOR, "green")
        assertEquals(text("{textcolour: red}", "A", "{textcolour: green}", "B", "{textcolour: red}", "C", "{textcolour}"), again?.text)
    }

    @Test
    fun `a line coloured after a coloured stretch has ended gives the lines after it the reader’s colour`() {
        val ended = ChordProBlockChanges.withLinesColored(text("{textcolour: red}", "X", "{textcolour}", "Y", "Z"), 3..3, Setting.TEXT_COLOR, "blue")
        assertEquals(text("{textcolour: red}", "X", "{textcolour}", "{textcolour: blue}", "Y", "{textcolour}", "Z"), ended?.text)
        val unreadable = ChordProBlockChanges.withLinesColored(text("{textcolour: red}", "X", "{textcolour: zzz}", "", "Y", "Z"), 4..4, Setting.TEXT_COLOR, "blue")
        assertEquals(text("{textcolour: red}", "X", "{textcolour: zzz}", "", "{textcolour: blue}", "Y", "{textcolour}", "Z"), unreadable?.text)
    }

    @Test
    fun `a line between another colour pair is wrapped in its own`() {
        val colored = ChordProBlockChanges.withLinesColored(text("{chordcolour: red}", "B", "{chordcolour}"), 1..1, Setting.TEXT_COLOR, "blue")?.text
        assertEquals(text("{chordcolour: red}", "{textcolour: blue}", "B", "{textcolour}", "{chordcolour}"), colored)
        assertNull(ChordProBlockChanges.withLinesColored(text("A"), 0..0, Setting.TEMPO, "red"))
        assertNull(ChordProBlockChanges.withLinesColored(text("A"), 3..3, Setting.TEXT_COLOR, "red"))
    }

    private val threeParts = text(
        "{title: Song}", "{tempo: 100}", "", "{start_of_verse}", "[G]First", "{end_of_verse}", "",
        "{start_of_chorus}", "[C]Second", "{end_of_chorus}", "", "{start_of_verse}", "Third", "{end_of_verse}",
    )

    @Test
    fun `a tempo change between two parts holds for every part after it`() {
        val added = ChordProBlockChanges.withChangeBefore(threeParts, block = 1, Setting.TEMPO, songValue = "120")!!
        val change = ChordProBlockChanges.changeAt(added.text, added.lines.single())!!
        assertEquals("100", change.value)
        val set = ChordProBlockChanges.withChangeWritten(added.text, change, "140")!!
        assertEquals(threeParts.replace("{start_of_chorus}", "{tempo: 140}\n{start_of_chorus}"), set)
        assertEquals(listOf("100", "140", "140"), ChordProBlockTimings.timingsOf(set).map { it.tempo })
        assertEquals(threeParts, ChordProBlockChanges.withChangeRemoved(added.text, change))
    }

    @Test
    fun `a change asked for where one stands between two parts is that one`() {
        val added = ChordProBlockChanges.withChangeBefore(threeParts, block = 2, Setting.KEY_CHANGE, songValue = "0")!!
        assertEquals("+1", ChordProBlockChanges.changeAt(added.text, added.lines.single())!!.value)
        assertEquals(added, ChordProBlockChanges.withChangeBefore(added.text, block = 2, Setting.KEY_CHANGE, songValue = "0"))
    }

    @Test
    fun `a key change added after one that was given back counts from the key given back`() {
        val restored = threeParts.replace("[C]Second", "{transpose: +2}\n[C]Second\n{transpose}")
        val added = ChordProBlockChanges.withChangeBefore(restored, block = 2, Setting.KEY_CHANGE, songValue = "0")!!
        assertEquals("+1", ChordProBlockChanges.changeAt(added.text, added.lines.single())!!.value)
        val spelled = threeParts.replace("[C]Second", "{transpose: +2}\n{transpose: 3f}\n[C]Second\n{transpose}")
        val afterSpelled = ChordProBlockChanges.withChangeBefore(spelled, block = 2, Setting.KEY_CHANGE, songValue = "0")!!
        assertEquals("+3", ChordProBlockChanges.changeAt(afterSpelled.text, afterSpelled.lines.single())!!.value)
    }

    @Test
    fun `no change is added before the part opening the song`() {
        assertNull(ChordProBlockChanges.withChangeBefore(threeParts, block = 0, Setting.TEMPO, songValue = "120"))
        assertNull(ChordProBlockChanges.withChangeBefore(threeParts, block = 3, Setting.TEMPO, songValue = "120"))
    }

    @Test
    fun `every change before any kind of part is among the contents once and where it is written`() {
        val parts = listOf(
            listOf("{start_of_verse}", "[G]Words", "{end_of_verse}"),
            listOf("[G]Words of a paragraph"),
            listOf("{chorus}"),
            listOf("{comment: Bridge}", "[G]Words"),
            listOf("{start_of_grid}", "| G . . . |", "{end_of_grid}"),
            listOf("{start_of_tab}", "e|--0--|", "{end_of_tab}"),
            listOf("{start_of_bridge}", "{end_of_bridge}"),
        )
        val changes = mapOf("{tempo: 90}" to Setting.TEMPO, "{time: 3/4}" to Setting.TIME, "{transpose: +2}" to Setting.KEY_CHANGE, "{key: A}" to Setting.KEY)
        val opening = listOf("{title: Song}", "{tempo: 100}", "", "{start_of_chorus}", "[C]Opening", "{end_of_chorus}", "")
        parts.forEach { part ->
            changes.forEach { (line, setting) ->
                val text = text(*(opening + line + part).toTypedArray())
                val found = changesOf(text)
                assertEquals(listOf(setting to opening.size), found.map { it.setting to it.line }, text)
                assertEquals(found.single(), ChordProBlockChanges.changeAt(text, opening.size), text)
            }
        }
    }

    @Test
    fun `a tempo after the last part and one the app cannot read before a part are among the contents`() {
        val contents = ChordProSongBlocks.blocksOf(
            text("{start_of_verse}", "One", "{end_of_verse}", "", "{tempo: fast}", "{start_of_verse}", "Two", "{end_of_verse}", "", "{tempo: 90}"),
        ).last().contents
        assertEquals(SongBlockContent.Other(SongBlockContent.Kind.OTHER, null, 4, 4), contents.first())
        assertEquals(Change(Setting.TEMPO, "90", 9, 9), contents.last())
    }
}
