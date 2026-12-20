/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TabDrawnBarsTest {

    private val written = RealTabs.AMAZING_GRACE.lines().dropWhile { !it.startsWith("{start_of_tab") }.drop(1).takeWhile { !it.startsWith("{end_of_tab") }

    @Test
    fun `a run as written has the bars and moments its playback hears`() {
        val heard = ChordProTabPlayback.tabsOf(ChordProParser.parse(RealTabs.AMAZING_GRACE), ChordProTabPlaybackTest.PLAYER).single().bars
        val drawn = TabDrawnBars.of(written)
        assertEquals(heard.map { it.system to it.bar }, drawn.map { it.system to it.bar })
        assertEquals(heard.map { it.columns }, drawn.map { it.columns })
        assertEquals(heard.map { bar -> bar.moments.map { it.column } }, drawn.map { it.moments })
    }

    @Test
    fun `a run moved to other strings keeps every bar and moment in order - its columns widened`() {
        val tuning = TabTuning("guitar", ChordProTabPlaybackTest.GUITAR.strings.map { it + 2 })
        val moved = ChordProTransposer.transpose(ChordProParser.parse(RealTabs.AMAZING_GRACE), 0, tabPlayer = ChordProTabPlaybackTest.PLAYER.withTuning(tuning))
        val lines = moved.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.text }
        val drawn = TabDrawnBars.of(lines)
        assertTrue(lines.zip(written).any { (movedLine, writtenLine) -> movedLine.length > writtenLine.length })
        assertEquals(6, drawn.size)
        assertTrue(drawn.all { it.moments.size == 6 })
    }

    @Test
    fun `each row of a wrapped run says the columns it was cut from`() {
        val lines = listOf("  Am", "e|--0-----|---3----|", "B|--1-----|---1----|")
        val rows = ChordProTabWrapper.wrapLines(lines, maxColumns = 14)
        val continuation = rows[1].first()
        assertEquals(1, continuation.line)
        assertEquals("e|---3----|", continuation.text)
        assertEquals(continuation.text.indexOf('3'), continuation.columnOf(lines[1].lastIndexOf('3')))
        assertNull(continuation.columnOf(lines[1].indexOf('0')))
        assertEquals(lines[1].indexOf('0'), rows[0][1].columnOf(lines[1].indexOf('0')))
    }

    @Test
    fun `a tab is found by any of its lines and nothing else is`() {
        val text = "{title: Song}\n{start_of_tab: Riff}\ne|-0-|\n{end_of_tab}\n{start_of_tab}\nB|-1-|\n{end_of_tab}"
        assertEquals(0, ChordProTabBacking.environmentsIn(text)[1])
        assertEquals(0, ChordProTabBacking.environmentsIn(text)[2])
        assertEquals(1, ChordProTabBacking.environmentsIn(text)[5])
        assertNull(ChordProTabBacking.environmentsIn(text)[0])
    }

    @Test
    fun `a system of thousands of bars is found in time in proportion to its width`() {
        assertTakesTimeInProportion(
            wholeSize = 16_384,
            inputOf = { bars -> listOf("e", "B", "G", "D", "A", "E").map { "$it|" + "1|".repeat(bars) } },
            read = { lines -> TabDrawnBars.of(lines) },
        )
    }

    private fun TabPlayer.withTuning(tuning: TabTuning) = TabPlayer(selectors, tuning, hidesTabs, assumedTuning, stringName, notation)
}
