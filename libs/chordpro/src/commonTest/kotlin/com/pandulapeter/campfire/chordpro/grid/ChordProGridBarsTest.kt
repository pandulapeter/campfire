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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordProGridBarsTest {

    private fun lines(vararg lines: String) = ChordProGridBars.linesOf(gridTokens(*lines))

    @Test
    fun `every bar line kind is read on both sides of its bars`() {
        val bars = lines("|: C | D :|: E || F |. G | A").single().bars
        assertEquals(
            listOf(
                GridBarLineKind.REPEAT_START to GridBarLineKind.SINGLE,
                GridBarLineKind.SINGLE to GridBarLineKind.REPEAT_BOTH,
                GridBarLineKind.REPEAT_BOTH to GridBarLineKind.DOUBLE,
                GridBarLineKind.DOUBLE to GridBarLineKind.FINAL,
                GridBarLineKind.FINAL to GridBarLineKind.SINGLE,
                GridBarLineKind.SINGLE to GridBarLineKind.SINGLE,
            ),
            bars.map { it.opening to it.closing },
        )
    }

    @Test
    fun `a volta bar line keeps its kind and numbers the bar it opens`() {
        val bars = lines("|: C |1 D :|2> E |").single().bars
        assertEquals(listOf(null, 1, 2), bars.map { it.volta })
        assertEquals(listOf(null, "1", "2"), bars.map { it.voltaLabel })
        assertEquals(GridBarLineKind.REPEAT_END, bars[1].closing)
        assertEquals(GridBarLineKind.REPEAT_END, bars[2].opening)
    }

    @Test
    fun `a strum row is marked and one written without bar lines is told apart`() {
        val (chords, strums, bare) = lines("| C . |", "|S d u |", "|s d u |")
        assertFalse(chords.isStrumRow)
        assertTrue(strums.isStrumRow && strums.hasBarLines)
        assertTrue(bare.isStrumRow && !bare.hasBarLines)
    }

    @Test
    fun `repeat signs say how many bars they play again and the bar a two-bar sign covers`() {
        val bars = lines("| C . . . | % | %% | | G |").single().bars
        assertEquals(listOf(0, 1, 2, 0, 0), bars.map { it.repeatedBars })
        assertEquals(listOf(false, false, false, true, false), bars.map { it.isCoveredByRepeat })
        assertEquals(listOf(true, false, false, false, true), bars.map { it.isTimed })
    }

    @Test
    fun `a two-bar repeat ending a line covers the empty first bar of the next chord line`() {
        val (_, strums, next) = lines("| C | G | %% |", "|S d d |", "| | Am |")
        assertEquals(listOf(true, false), next.bars.map { it.isCoveredByRepeat })
        assertFalse(strums.bars.any { it.isCoveredByRepeat })
        assertFalse(lines("| C | %% |", "| D | |")[1].bars.first().isCoveredByRepeat)
    }

    @Test
    fun `the common bar length is the most frequent and four where nothing counts`() {
        assertEquals(3, ChordProGridBars.commonBarLength(lines("| C . . | G . . | D . . . |")))
        assertEquals(4, ChordProGridBars.commonBarLength(lines("| C . | G . . . |")))
        assertEquals(4, ChordProGridBars.commonBarLength(emptyList()))
    }

    @Test
    fun `margins stay text`() {
        val line = lines("Intro | C . | x2").single()
        assertEquals("Intro" to "x2", line.margin to line.trailing)
        assertEquals(listOf(listOf<GridToken>(GridToken.Chord("C"), GridToken.Beat)), line.bars.map { it.cells })
    }
}

/** The token lines of a grid environment holding [lines], as the parser reads them. */
internal fun gridTokens(vararg lines: String) = ChordProParser.parse(lines.joinToString("\n", prefix = "{start_of_grid}\n", postfix = "\n{end_of_grid}"))
    .blocks.filterIsInstance<ChordProBlock.Section>()
    .flatMap { it.lines }
    .filterIsInstance<ChordProLine.Grid>()
    .map { it.tokens }
