/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackingShortBarsTest {

    private suspend fun loopOf(vararg lines: String) =
        backingLoopOf(BackingSource(text = lines.joinToString("\n")), storedShapes = emptyMap(), referencePitch = 440)!!

    /** A song written as a chart counted a cell to the beat: a grid row over each sung line, some bars of two beats. */
    private val chart = arrayOf(
        "{title: Paper Lanterns}",
        "{time: 4/4}",
        "{comment: Intro}",
        "{start_of_grid}",
        "| F . . . | Dm . . . |",
        "| Am . . . | G . |",
        "{end_of_grid}",
        "",
        "{start_of_grid}",
        "| C . . . | Dm . . . |",
        "{end_of_grid}",
        "Lanterns drifting down the lane",
        "{start_of_grid}",
        "| Dm . Am . | G . |",
        "{end_of_grid}",
        "Paper folded in the rain",
    )

    @Test
    fun `every grid row of a chart between its lyrics plays in the song’s order`() = runTest {
        val loop = loopOf(*chart)
        assertEquals(8, loop.accompaniment.bars)
        assertEquals(listOf(0, 1, 2), loop.spans.map { it.environment })
        assertEquals(listOf(0, 4, 6), loop.spans.map { it.firstBar })
    }

    @Test
    fun `a bar of a chart counted to the beat that holds fewer beats lasts as many`() = runTest {
        assertEquals(mapOf(3 to 2, 7 to 2), loopOf(*chart).accompaniment.shortBars)
    }

    @Test
    fun `a chorus sung in 3 over a hidden grid leaves the verse’s short bar short`() = runTest {
        val loop = loopOf(
            "{time: 4/4}",
            "{start_of_grid: Verse}", "| C . . . | G . | F . . . | Am . . . |", "| C . . . | F . . . |", "{end_of_grid}",
            "{start_of_grid: Chorus}", "{x_campfire_hidden}", "| F . . | C . . |", "{end_of_grid}",
            "{time: 3/4}", "{start_of_chorus}", "{x_campfire_over: Chorus}", "[F]Round and [C]round", "{end_of_chorus}",
        )
        assertEquals(mapOf(1 to 2), loop.accompaniment.shortBars)
        assertEquals(listOf(4, 3), listOf(loop.accompaniment.spanAt(0), loop.accompaniment.spanAt(6)).map { it?.timeSignature?.beats })
    }

    @Test
    fun `a short bar sounds only within its beats and the next bar starts after them`() = runTest {
        val loop = loopOf("{start_of_grid}", "| C . . . | G . | F . . . |", "{end_of_grid}")
        val beat = Accompaniment.TICKS_PER_BEAT
        val strums = loop.accompaniment.tracks.single().hits.map { it.tick / beat }
        // The automatic guitar strums every beat: four in the first bar, two in the short one, none in its two left over.
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 8, 9, 10, 11), strums)
        assertEquals(mapOf(1 to 2), loop.accompaniment.shortBars)
    }

    @Test
    fun `a bar halved without a beat held on keeps the whole bar`() = runTest {
        val loop = loopOf("{start_of_grid}", "| C . . . | C G | G | F . . . |", "{end_of_grid}")
        assertTrue(loop.accompaniment.shortBars.isEmpty())
    }

    @Test
    fun `a chart not counted to the beat has no short bar`() = runTest {
        val eighths = loopOf("{start_of_grid}", "| C . . . . . . . | G . . . |", "| F . . . . . . . | C . . . . . . . |", "{end_of_grid}")
        assertTrue(eighths.accompaniment.shortBars.isEmpty())
        val halves = loopOf("{start_of_grid}", "| C . | G . | F . |", "{end_of_grid}")
        assertTrue(halves.accompaniment.shortBars.isEmpty())
    }

    @Test
    fun `a tab’s bar neither votes nor is ever short`() {
        fun bar(cells: Int, chords: List<Double>, isTab: Boolean = false) =
            GridPlayedBar(chords = chords.map { GridPlayedChord("C", it) }, cells = cells, strokes = null, line = 0, bar = 0, isTab = isTab)
        val counted = listOf(bar(4, listOf(4.0)), bar(4, listOf(4.0)), bar(2, listOf(2.0)))
        val tabs = List(5) { bar(8, listOf(8.0), isTab = true) } + bar(2, listOf(2.0), isTab = true)
        assertEquals(mapOf(2 to 2), shortBarsOf(counted + tabs, beats = List(counted.size + tabs.size) { 4 }))
    }
}
