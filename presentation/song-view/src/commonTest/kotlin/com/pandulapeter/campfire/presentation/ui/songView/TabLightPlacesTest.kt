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
    fun `a moment is the last one started by the fraction of the bar heard`() {
        val tab = TabHeard(environment = 0, system = 0, bar = 0, index = 0, moments = listOf(0f, 1 / 6f, 2 / 6f, 0.5f))
        assertEquals(0, tab.momentAt(0.1f))
        assertEquals(2, tab.momentAt(2 / 6f))
        assertEquals(3, tab.momentAt(0.9f))
        assertEquals(null, TabHeard(0, 0, 0, 0, listOf(0.5f)).momentAt(0.2f))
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
}
