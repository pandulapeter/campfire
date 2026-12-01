/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.presentation.ui.chords.model.MAX_SONG_CHORDS
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordRowsTest {

    @Test
    fun `a tap finds the cell drawn under it`() {
        // Two rows of 50 px wide cells 10 px apart: cells 0 and 1 over cell 2, the first row 80 px tall.
        val widths = intArrayOf(50, 50, 50)
        val heights = intArrayOf(80, 60, 70)
        fun at(x: Float, y: Float, isRightToLeft: Boolean = false) =
            chordCellAt(x, y, width = 120, starts = intArrayOf(0, 2), rows = 0..1, cellWidths = widths, cellHeights = heights, headingHeights = IntArray(2), gap = 10, isRightToLeft = isRightToLeft)
        assertEquals(0, at(10f, 10f))
        assertEquals(1, at(70f, 75f))
        assertEquals(2, at(10f, 95f))
        assertEquals(-1, at(55f, 10f))
        assertEquals(-1, at(10f, 85f))
        assertEquals(-1, at(70f, 95f))
        assertEquals(-1, at(10f, 165f))
        assertEquals(0, at(110f, 10f, isRightToLeft = true))
        assertEquals(1, at(50f, 10f, isRightToLeft = true))
        assertEquals(2, at(100f, 95f, isRightToLeft = true))
    }

    @Test
    fun `a row under a key's heading is hit below it`() {
        fun at(y: Float) = chordCellAt(
            10f, y, width = 120, starts = intArrayOf(0, 2), rows = 0..1, cellWidths = intArrayOf(50, 50, 50), cellHeights = intArrayOf(80, 60, 70),
            headingHeights = intArrayOf(0, 30), gap = 10, isRightToLeft = false,
        )
        assertEquals(-1, at(100f))
        assertEquals(2, at(125f))
    }

    @Test
    fun `each key's chords start a row of their own and are balanced alone`() {
        assertContentEquals(intArrayOf(0, 2, 4), chordRowStarts(IntArray(5) { 56 }, groupStarts = intArrayOf(0, 2), gap = 6, width = 2 * 56 + 6))
        assertContentEquals(intArrayOf(0, 3), chordRowStarts(IntArray(5) { 56 }, groupStarts = intArrayOf(0, 3), gap = 6, width = Int.MAX_VALUE))
    }

    @Test
    fun `a chunk is hit from its own first row`() {
        assertEquals(
            2,
            chordCellAt(10f, 5f, width = 120, starts = intArrayOf(0, 2), rows = 1..1, cellWidths = intArrayOf(50, 50, 50), cellHeights = intArrayOf(80, 60, 70), headingHeights = IntArray(2), gap = 10, isRightToLeft = false),
        )
    }

    @Test
    fun `cells flow into rows at the width`() {
        assertContentEquals(intArrayOf(0, 2), chordRowStarts(intArrayOf(56, 56, 56), groupStarts = intArrayOf(0), gap = 6, width = 118))
        assertContentEquals(intArrayOf(0, 1, 2), chordRowStarts(intArrayOf(56, 56, 56), groupStarts = intArrayOf(0), gap = 6, width = 117))
        assertContentEquals(intArrayOf(0), chordRowStarts(intArrayOf(56, 56, 56), groupStarts = intArrayOf(0), gap = 6, width = Int.MAX_VALUE))
    }

    @Test
    fun `the cells are shared out evenly between as few rows as the width allows`() {
        // Six of nine fit on a line: two rows still, but five over four rather than six over three.
        assertContentEquals(intArrayOf(0, 5), chordRowStarts(IntArray(9) { 56 }, groupStarts = intArrayOf(0), gap = 6, width = 6 * 56 + 5 * 6))
        assertContentEquals(intArrayOf(0, 4, 7), chordRowStarts(IntArray(10) { 56 }, groupStarts = intArrayOf(0), gap = 6, width = 4 * 56 + 3 * 6))
        assertContentEquals(intArrayOf(0, 2), chordRowStarts(intArrayOf(100, 56, 56, 56), groupStarts = intArrayOf(0), gap = 6, width = 250))
    }

    @Test
    fun `a cell wider than the width is a row of its own`() {
        assertContentEquals(intArrayOf(0, 1, 2), chordRowStarts(intArrayOf(56, 200, 56), groupStarts = intArrayOf(0), gap = 6, width = 120))
        assertEquals(0, chordRowStarts(IntArray(0), groupStarts = intArrayOf(0), gap = 6, width = 120).size)
    }

    @Test
    fun `a slot holds the row its index names and the last one the rest`() {
        assertEquals(1..1, slotRows(rowCount = 5, firstSlot = 1, lastSlot = 1, isLastSlot = false))
        assertEquals(3..4, slotRows(rowCount = 5, firstSlot = 3, lastSlot = 3, isLastSlot = true))
        assertTrue(slotRows(rowCount = 2, firstSlot = 3, lastSlot = 3, isLastSlot = false).isEmpty())
        assertEquals(0..4, slotRows(rowCount = 5, firstSlot = 0, lastSlot = 47, isLastSlot = true))
    }

    @Test
    fun `the slots are as many as the cells up to the cap`() {
        assertEquals(1, chordSlotCount(1))
        assertEquals(5, chordSlotCount(5))
        assertEquals(48, chordSlotCount(48))
        assertEquals(MAX_CHORD_SLOTS, chordSlotCount(60))
        assertEquals(MAX_SONG_CHORDS, MAX_CHORD_SLOTS)
    }
}
