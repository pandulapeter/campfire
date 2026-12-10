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

import com.pandulapeter.campfire.presentation.ui.songLayout.GridBar
import com.pandulapeter.campfire.presentation.ui.songLayout.GridEdge
import com.pandulapeter.campfire.presentation.ui.songLayout.GridSegment
import com.pandulapeter.campfire.presentation.ui.songLayout.PlacedGridBar
import com.pandulapeter.campfire.presentation.ui.songLayout.PlacedGridSegment
import kotlin.test.Test
import kotlin.test.assertEquals

class GridBarProgressTest {

    @Test
    fun `a bar fills through each beat by the tempo from the beats before it`() {
        // 120 bpm: 500 ms a beat.
        assertEquals(0f, barFractionOf(beatIndex = 0, beats = 4, millisSinceBeat = 0, bpm = 120))
        assertEquals(0.125f, barFractionOf(beatIndex = 0, beats = 4, millisSinceBeat = 250, bpm = 120))
        assertEquals(0.5f, barFractionOf(beatIndex = 2, beats = 4, millisSinceBeat = 0, bpm = 120))
        assertEquals(1f, barFractionOf(beatIndex = 3, beats = 4, millisSinceBeat = 500, bpm = 120))
    }

    @Test
    fun `a late beat holds the fill at its end rather than running into the next`() =
        assertEquals(0.5f, barFractionOf(beatIndex = 0, beats = 2, millisSinceBeat = 5_000, bpm = 120))

    @Test
    fun `a bar of another meter fills by its own beats`() =
        assertEquals(0.5f, barFractionOf(beatIndex = 1, beats = 3, millisSinceBeat = 250, bpm = 120))

    @Test
    fun `the fill runs from the box’s edge to its other edge`() {
        val placed = bar(x = 10f, width = 100f, Triple(GridSegment.Chord(listOf("C"), beats = 4), 14f, 92f))
        assertEquals(10f, gridBarFillEndOf(placed, 0f))
        assertEquals(110f, gridBarFillEndOf(placed, 1f))
        assertEquals(60f, gridBarFillEndOf(placed, 0.5f))
    }

    @Test
    fun `the fill crosses each chord while its beats are heard however wide its name is`() {
        // A long name takes 80 of a 100 wide bar for its one beat; the three beats held after it take the other 20.
        val placed = bar(
            x = 0f,
            width = 100f,
            Triple(GridSegment.Chord(listOf("Cmaj7sus4"), beats = 1), 0f, 80f),
            Triple(GridSegment.Hold(beats = 3), 80f, 20f),
        )
        assertEquals(40f, gridBarFillEndOf(placed, 0.125f))
        assertEquals(80f, gridBarFillEndOf(placed, 0.25f))
        assertEquals(90f, gridBarFillEndOf(placed, 0.625f))
    }

    private fun bar(x: Float, width: Float, vararg segments: Triple<GridSegment, Float, Float>) = PlacedGridBar(
        bar = GridBar(opening = GridEdge.PLAIN, closing = GridEdge.PLAIN, volta = null, segments = segments.map { it.first }, beats = segments.sumOf { it.first.beats }),
        row = 0,
        x = x,
        width = width,
        segments = segments.map { (segment, segmentX, segmentWidth) -> PlacedGridSegment(segment, x = segmentX, width = segmentWidth) },
    )
}
