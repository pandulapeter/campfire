/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBars
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TabLightPlacesTest {

    @Test
    fun `the bar and the moment heard are lit where they are drawn - through a move to other strings and a wrap`() {
        val song = ChordProParser.parse(SONG)
        val heard = ChordProTabPlayback.tabsOf(song, player(GUITAR)).single().bars
        // A guitar tuned a whole step up moves every open string to the twelfth fret's octave: two digits, wider columns.
        val moved = ChordProTransposer.transpose(song, 0, tabPlayer = player(TabTuning("guitar", GUITAR.strings.map { it + 2 })))
        val lines = moved.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.text }
        val drawn = TabDrawnBars.of(lines)
        val rows = ChordProTabWrapper.wrapLines(lines, maxColumns = 24)
        assertTrue(rows.size > 2, "The run wraps")
        heard.forEach { bar ->
            val drawnBar = drawn.single { it.system == bar.system && it.bar == bar.bar }
            val boxes = rows.mapNotNull { row -> tabLitBoxOf(row, drawnBar)?.let { row to it } }
            assertTrue(boxes.isNotEmpty())
            boxes.forEach { (row, box) ->
                val staff = row[box.fromLine].text
                assertEquals('|', staff[box.fromColumn - 1], "The light starts at a bar line")
                assertTrue(staff.getOrNull(box.toColumn).let { it == '|' || it == null }, "The light ends at a bar line or the row's end")
            }
            bar.moments.indices.forEach { moment ->
                val frets = rows.flatMap { row -> tabLitFretsOf(row, drawnBar, moment).map { fret -> row[fret.line].text.drop(fret.column).takeWhile(Char::isDigit) } }
                val written = bar.moments[moment].notes.map { it.fret }
                assertEquals(written.size, frets.size, "Every string the moment strikes is lit")
                assertTrue(frets.all { fret -> fret.toInt() in written.map { it - 2 }.flatMap { listOf(it, it + 12) } })
            }
        }
    }

    @Test
    fun `the bars played are dimmed from their row’s start - the strings’ names with the first of them`() {
        val lines = listOf("e|--0--|--1--|--2--|", "B|--0--|--1--|--2--|")
        val drawn = TabDrawnBars.of(lines)
        val row = ChordProTabWrapper.wrapLines(lines, maxColumns = 80).single()
        val boxes = tabPlayedBoxesOf(row, listOf(drawn[0] to 1f, drawn[1] to 0.5f))
        assertEquals(listOf(0, tabLitBoxOf(row, drawn[1])?.fromColumn), boxes.map { (box, _) -> box.fromColumn })
        assertEquals(listOf(1f, 0.5f), boxes.map { (_, dimming) -> dimming })
        assertEquals(tabLitBoxOf(row, drawn[0])?.toColumn, boxes.first().first.toColumn)
        assertEquals(emptyList(), tabPlayedBoxesOf(row, emptyList()))
    }

    @Test
    fun `a moment is the last one started by the fraction of the bar heard`() {
        val tab = TabHeard(environment = 0, system = 0, bar = 0, index = 0, moments = listOf(0f, 1 / 6f, 2 / 6f, 0.5f))
        assertEquals(0, tab.momentAt(0.1f))
        assertEquals(2, tab.momentAt(2 / 6f))
        assertEquals(3, tab.momentAt(0.9f))
        assertEquals(null, TabHeard(0, 0, 0, 0, listOf(0.5f)).momentAt(0.2f))
    }

    @Test
    fun `every fret of a chord aligned to the right is lit at once - moved up and down too`() {
        val text = "{time: 4/4}\n{sot}\ne|--------------------------|\nB|--------------------------|\nG|--------------------------|\n" +
            "D|-12-12-10-12--------------|\nA|-12-12-10-12----12----11--|\nE|-10-10--8-10--------------|\n{eot}"
        val song = ChordProParser.parse(text)
        val tab = ChordProTabPlayback.tabsOf(song, player(GUITAR)).single()
        val heard = SongHeardBar(environment = 0, line = 0, bar = 0, index = 0, isTab = true).let { tabHeardOf(it, tab, isAlone = false)!! }
        val lit = heard.litMomentAt(2 / 8f, beatEnd = 0.5f)!!
        listOf(0 to listOf("10", "10", "8"), 2 to listOf("12", "12", "10"), -2 to listOf("8", "8", "6")).forEach { (semitones, expected) ->
            val lines = ChordProTransposer.transpose(song, semitones).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.text }
            val drawn = TabDrawnBars.of(lines).single()
            val row = ChordProTabWrapper.wrapLines(lines, maxColumns = 80).single()
            assertEquals(lit.count, drawn.moments.size)
            val frets = lit.moments.flatMap { tabLitFretsOf(row, drawn, it) }.sortedBy { it.line }
            assertEquals(expected, frets.map { fret -> row[fret.line].text.drop(fret.column).takeWhile(Char::isDigit) }, "Moved by $semitones")
        }
    }

    private fun player(tuning: TabTuning) = TabPlayer(
        selectors = listOf("guitar"),
        tuning = tuning,
        hidesTabs = false,
        assumedTuning = { notes, _ -> GUITAR.takeIf { it.strings.size == notes.size } },
        stringName = { NOTE_NAMES[it.mod(12)] },
        notation = ChordNotation.STANDARD,
    )

    private companion object {
        val GUITAR = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64))
        val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        const val SONG = """{time: 3/4}
{start_of_tab: Picking pattern}
  G             G7            C
e|-------3-----|-------1-----|-------0-----|
B|-----0---0---|-----0---0---|-----1---1---|
G|---0-------0-|---0-------0-|---0-------0-|
D|-------------|-------------|-------------|
A|-------------|-------------|-3-----------|
E|-3-----------|-3-----------|-------------|
{end_of_tab}"""
    }

    @Test
    fun `the moment lit is the one sounding by the beat heard and the tempo - never the next beat’s before it is heard`() {
        // Amazing Grace’s picking: six eighths of 3·4 at 80, a beat of 750 ms.
        val tab = TabHeard(0, 0, 0, 0, List(6) { it / 6f })
        fun lit(beatIndex: Int, millis: Long) = tab.momentHeardAt(beatIndex, beats = 3, millisSinceBeat = millis, bpm = 80)
        assertEquals(0, lit(0, 0))
        assertEquals(0, lit(0, 370))
        assertEquals(1, lit(0, 375))
        assertEquals(2, lit(1, 0))
        assertEquals(3, lit(1, 745))
        assertEquals(3, lit(1, 2_000))
        assertEquals(4, lit(2, 0))
        assertEquals(5, lit(2, 2_000))
    }
}
