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

import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.model.GridStroke
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProGridPlaybackTest {

    private fun play(vararg lines: String) = ChordProGridPlayback.barsOf(gridTokens(*lines))

    /** Each heard bar as its chords' names joined, a chord lasting the bar alone written bare. */
    private fun heard(vararg lines: String) = play(*lines).map { bar -> bar.chords.joinToString(" ") { it.name ?: "-" } }

    private fun chord(name: String?, cells: Double) = GridPlayedChord(name, cells)

    @Test
    fun `a long run of closing voltas is played in time proportional to its length`() {
        assertTakesTimeInProportion(
            wholeSize = 16_000,
            inputOf = { size -> gridTokens("|1 C " + ":|1 C ".repeat(size) + ":|") },
            read = { ChordProGridPlayback.barsOf(it) },
        )
    }

    @Test
    fun `a chord lasts until the next one and a dot or a slash lengthens it`() {
        val bars = play("| Dm . Am / | Am . . E7 |")
        assertEquals(listOf(chord("Dm", 2.0), chord("Am", 2.0)), bars[0].chords)
        assertEquals(listOf(chord("Am", 3.0), chord("E7", 1.0)), bars[1].chords)
        assertEquals(listOf(4, 4), bars.map { it.cells })
    }

    @Test
    fun `chords joined by a tilde share their cell`() {
        assertEquals(listOf(chord("C", 0.5), chord("G", 1.5), chord("Am", 2.0)), play("| C~G . Am . |").single().chords)
    }

    @Test
    fun `beats before a bar’s first chord and an empty bar hold the chord before`() {
        val bars = play("| C . . . | . . G . | | D . . . |")
        assertEquals(listOf(chord("C", 2.0), chord("G", 2.0)), bars[1].chords)
        assertEquals(listOf(chord("G", 4.0)), bars[2].chords)
    }

    @Test
    fun `a repeat cell lengthens the chord before it`() {
        assertEquals(listOf(chord("C", 2.0), chord("G", 2.0)), play("| C % G . |").single().chords)
    }

    @Test
    fun `nothing sounds before the first chord or on a no chord`() {
        val bars = play("| . . C . | N.C. . . . |")
        assertEquals(listOf(chord(null, 2.0), chord("C", 2.0)), bars[0].chords)
        assertEquals(listOf(chord(null, 4.0)), bars[1].chords)
    }

    @Test
    fun `a grid with no chords plays silent bars and a strum row alone none`() {
        val silent = play("| . . . . | % | |")
        assertEquals(3, silent.size)
        assertTrue(silent.all { bar -> bar.chords.all { it.name == null } })
        assertEquals(emptyList(), play("|S d u d u |"))
        assertEquals(emptyList(), ChordProGridPlayback.barsOf(emptyList()))
    }

    @Test
    fun `a three-four grid has bars of three cells and empty bars as long`() {
        val bars = play("| G . . | D . . | | % |")
        assertEquals(listOf(3, 3, 3, 3), bars.map { it.cells })
        assertEquals(listOf("G", "D", "D", "D"), heard("| G . . | D . . | | % |"))
    }

    @Test
    fun `a one-bar repeat plays the bar before again and a two-bar repeat the two before`() {
        assertEquals(listOf("C", "C", "G", "C", "G", "Am"), heard("| C . . . | % | G . . . | %% | | Am . . . |"))
    }

    @Test
    fun `a two-bar repeat ending a line plays its second bar where the next line’s empty first bar is`() {
        assertEquals(listOf("C", "G", "C", "G", "Am"), heard("| C | G | %% |", "| | Am |"))
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 1 to 1), play("| C | G | %% |", "| | Am |").map { it.line to it.bar })
    }

    @Test
    fun `a repeated bar is lit where its sign is written`() {
        val bars = play("| C | G | %% | |")
        assertEquals(listOf(0, 1, 2, 3), bars.map { it.bar })
    }

    @Test
    fun `plain double and final bar lines change nothing heard`() {
        assertEquals(listOf("C", "D", "E", "F"), heard("| C || D |. E | F"))
    }

    @Test
    fun `a repeat plays its bars twice`() {
        assertEquals(listOf("A", "B", "C", "B", "C", "D"), heard("| A |: B | C :| D |"))
    }

    @Test
    fun `a closing repeat with no opening one goes back to the start`() {
        assertEquals(listOf("A", "B", "A", "B", "C"), heard("| A | B :| C |"))
    }

    @Test
    fun `a closing repeat after another goes back only to it`() {
        assertEquals(listOf("A", "A", "B", "B"), heard("| A :| B :|"))
    }

    @Test
    fun `a bar line closing one repeat and opening the next repeats both`() {
        assertEquals(listOf("A", "A", "B", "B"), heard("|: A :|: B :|"))
    }

    @Test
    fun `a repeat runs across lines`() {
        assertEquals(listOf("A", "B", "A", "B", "C"), heard("|: A |", "| B :|", "| C |"))
    }

    @Test
    fun `voltas play their ending on its pass`() {
        assertEquals(listOf("A", "B", "A", "C", "D"), heard("|: A |1 B :|2 C | D |"))
    }

    @Test
    fun `a volta numbered zero or past reading plays as no volta`() {
        assertEquals(listOf("A", "B", "C"), heard("| A |0 B |99999999999 C |"))
        assertEquals(listOf("A", "A", "B"), heard("|: A :|0 B |"))
    }

    @Test
    fun `a first ending of several bars runs to the closing repeat`() {
        assertEquals(listOf("A", "B", "B7", "A", "C"), heard("|: A |1 B | B7 :|2 C |"))
    }

    @Test
    fun `three endings make three passes`() {
        assertEquals(listOf("A", "B", "A", "C", "A", "D"), heard("|: A |1 B :|2 C :|3 D |"))
    }

    @Test
    fun `a volta continued on the next line is the same ending`() {
        assertEquals(listOf("A", "B", "A", "C"), heard("|: A |1 B :|", "|2> C |"))
    }

    @Test
    fun `voltas of a repeat inside another repeat’s ending are its own`() {
        assertEquals(
            listOf("A", "B", "C", "B", "D", "E", "A", "B", "C", "B", "D", "F"),
            heard("|: A |: B |1 C :|2 D |1 E :|2 F |"),
        )
    }

    @Test
    fun `a trailing count repeats a line without signs that many times`() {
        assertEquals(listOf("A", "B", "A", "B", "A", "B", "C"), heard("| A | B | x3", "| C |"))
    }

    @Test
    fun `a trailing count on a line with a repeat sets its passes`() {
        assertEquals(listOf("A", "B", "B", "B", "B"), heard("| A |: B :| 4x"))
    }

    @Test
    fun `a strum row gives its strokes to the bars above it`() {
        val bars = play("| C . G . | D . . . |", "|S d u~d . x | . . . . |", "| E |")
        assertEquals(
            listOf(
                GridPlayedStroke(0.0, GridStroke.DOWN, 1.0),
                GridPlayedStroke(1.0, GridStroke.UP, 0.5),
                GridPlayedStroke(1.5, GridStroke.DOWN, 0.5),
                GridPlayedStroke(3.0, GridStroke.MUTED, 1.0),
            ),
            bars[0].strokes,
        )
        assertTrue(bars[1].strokes!!.isEmpty())
        assertNull(bars[2].strokes)
        assertEquals(listOf(0, 0, 2), bars.map { it.line })
    }

    @Test
    fun `a bar repeated by a sign keeps the strokes it was heard with unless its own row has some`() {
        val bars = play("| C . . . | % |", "|S d d d d |")
        assertEquals(bars[0].strokes, bars[1].strokes)
    }

    @Test
    fun `a bar’s cells divide it evenly whatever their number`() {
        val (two, threeAndOne, split) = play("| C G | C . . G | C~G . |")
        assertEquals(listOf(GridBarSpan(0.0, 0.5), GridBarSpan(0.5, 0.5)), two.chordSpans)
        assertEquals(listOf(GridBarSpan(0.0, 0.75), GridBarSpan(0.75, 0.25)), threeAndOne.chordSpans)
        assertEquals(listOf(GridBarSpan(0.0, 0.25), GridBarSpan(0.25, 0.75)), split.chordSpans)
        assertEquals(listOf(2, 4, 2), listOf(two, threeAndOne, split).map { it.cells })
    }

    @Test
    fun `a stroke’s span is its share of its cell as a fraction of the bar`() {
        val bar = play("| C . |", "|S d u~d |").single()
        assertEquals(listOf(GridBarSpan(0.0, 0.5), GridBarSpan(0.5, 0.25), GridBarSpan(0.75, 0.25)), bar.strokeSpans)
    }

    @Test
    fun `a strum bar longer than the chord bar above runs on into the next bars`() {
        val bars = play("| C . . . | G . . . |", "|S d u d u d u d u |")
        assertEquals(listOf(listOf(0.0, 1.0, 2.0, 3.0), listOf(0.0, 1.0, 2.0, 3.0)), bars.map { bar -> bar.strokes!!.map { it.cell } })
        assertEquals(listOf(GridStroke.DOWN, GridStroke.UP), bars[1].strokes!!.take(2).map { it.stroke })
    }

    @Test
    fun `a strum row without bar lines spreads over the bars and never past the last`() {
        val bars = play("| C . | G . | D . |", "|s d u d u d u d u")
        assertEquals(listOf(2, 2, 2), bars.map { it.strokes!!.size })
        assertTrue(bars.all { bar -> bar.strokes!!.all { it.cell < bar.cells } })
    }

    @Test
    fun `a strum bar after one that ran on starts where it stopped`() {
        val bars = play("| C . . . | G . . . | D . . . |", "|S d u d u d u | x x |")
        assertEquals(listOf(listOf(0.0, 1.0, 2.0, 3.0), listOf(0.0, 1.0, 2.0, 3.0), null), bars.map { bar -> bar.strokes?.map { it.cell } })
        assertEquals(GridStroke.MUTED, bars[1].strokes!![2].stroke)
    }

    @Test
    fun `a repeat sign’s own strokes are laid over the bar it plays`() {
        val bars = play("| C G | % | D . . . |", "|S d u | d u d u |")
        assertEquals(listOf(0.0, 0.5, 1.0, 1.5), bars[1].strokes!!.map { it.cell })
        assertEquals(2, bars[1].cells)
    }

    @Test
    fun `an endless count is bounded`() {
        assertEquals(16 * 2, play("| A | B | x999").size)
    }
}
