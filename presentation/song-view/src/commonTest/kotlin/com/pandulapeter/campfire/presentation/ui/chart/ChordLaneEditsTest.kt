/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordLaneEditsTest {

    private val c = listOf("C")
    private val g = listOf("G")
    private val hold = emptyList<String>()

    @Test
    fun `more parts hold the chords where they started`() {
        assertEquals(listOf(c, hold, g, hold), listOf(c, g).resized(4))
        assertEquals(listOf(c, hold, hold), listOf(c).resized(3))
    }

    @Test
    fun `fewer parts keep the chords starting where a part starts`() {
        assertEquals(listOf(c, g), listOf(c, hold, g, hold).resized(2))
        assertEquals(listOf(c, hold), listOf(c, hold, hold).resized(2))
        assertEquals(listOf(c), listOf(c, g).resized(1))
    }

    @Test
    fun `a part picked takes its chord and a whole cell may hold`() {
        assertEquals(listOf(listOf("Am"), g), listOf(c, g).withPart(0, 0, "Am", chordBefore = null))
        assertEquals(listOf(c, hold), listOf(c, g).withPart(1, 0, null, chordBefore = "C"))
        assertEquals(listOf(listOf("C", "F")), listOf(listOf("C", "G")).withPart(0, 1, "F", chordBefore = null))
    }

    @Test
    fun `a held half is written as the chord it holds since a grid cannot write a half that holds`() {
        val halved = listOf(listOf("C", "G"))
        assertEquals(listOf(listOf("C")), halved.withPart(0, 1, null, chordBefore = "D"))
        assertEquals(listOf(listOf("D", "G")), halved.withPart(0, 0, null, chordBefore = "D"))
        assertEquals(listOf(hold), halved.withPart(0, 0, null, chordBefore = "G"))
        assertEquals(halved, halved.withPart(0, 0, null, chordBefore = null))
    }

    @Test
    fun `a cell split in halves starts as its chord twice and is joined back to its first`() {
        assertEquals(listOf(listOf("C", "C"), g), listOf(c, g).withCellHalved(0, chordBefore = null))
        assertEquals(listOf(c, listOf("C", "C")), listOf(c, hold).withCellHalved(1, chordBefore = "C"))
        assertEquals(listOf(hold), listOf(hold).withCellHalved(0, chordBefore = null))
        assertEquals(listOf(listOf("C")), listOf(listOf("C", "G")).withCellJoined(0))
    }

    @Test
    fun `the chord before a cell is found back through the bar and the bars before`() {
        val bars = chordLaneOf(BackingDraftText.of(bpm = 120, style = null))!!.bars
        assertEquals("G", chordBefore(bars, 0, 2))
        assertEquals("G", chordBefore(bars, 1, 0))
        assertEquals("C", chordBefore(bars, 1, 3))
        assertNull(chordBefore(bars, 0, 0))
    }

    @Test
    fun `a root picked keeps the quality and a quality picked keeps the root`() {
        assertEquals("Ebm7", withRoot("F#m7", "Eb"))
        assertEquals("D", withRoot(null, "D"))
        assertEquals("F#sus4", withQuality("F#m7", "sus4"))
        assertEquals("Bb", withQuality("Bbm", ""))
    }

    @Test
    fun `a quality picked on a slash chord keeps its bass and a root picked drops it`() {
        assertEquals("Gmaj7/B", withQuality("G/B", "maj7"))
        assertEquals("m7", qualityOf("Am7/G"))
        assertEquals("C", withRoot("G/B", "C"))
        assertEquals("G/B", withBass("G", "B"))
        assertEquals("Gm7", withBass("Gm7/F", null))
    }

    @Test
    fun `a root is found among the keys whichever way either spells it`() {
        val keys = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
        assertEquals(1, rootIndexIn(keys, "Dbm"))
        assertEquals(10, rootIndexIn(keys, "A#7"))
        assertNull(rootIndexIn(keys, null))
    }
}
