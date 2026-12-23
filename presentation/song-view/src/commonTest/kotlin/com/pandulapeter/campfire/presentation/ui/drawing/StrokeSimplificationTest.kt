/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrokeSimplificationTest {

    @Test
    fun `a straight stroke is its two ends and a corner is kept`() {
        val straight = List(50) { Offset(it * 4f, 0.5f * (it % 2)) }
        assertEquals(listOf(straight.first(), straight.last()), simplifiedStroke(straight, tolerance = 3f))
        assertEquals(listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(100f, 80f)), simplifiedStroke(List(11) { Offset(it * 10f, 0f) } + List(8) { Offset(100f, (it + 1) * 10f) }, tolerance = 3f))
    }

    @Test
    fun `a circle stays within the tolerance of itself in far fewer points`() {
        val circle = List(400) { Offset(100 * cos(it * 2 * PI / 399).toFloat(), 100 * sin(it * 2 * PI / 399).toFloat()) }
        val kept = simplifiedStroke(circle, tolerance = 3f)
        assertTrue(kept.size in 8..40, "${kept.size} points")
        assertTrue(circle.all { point -> kept.zipWithNext().any { (start, end) -> distanceToSegment(point, start, end) <= 3.01f } })
    }

    @Test
    fun `a press that does not move is a dot`() {
        assertEquals(listOf(5, -20), strokePathOf(listOf(Offset(5f, -20f), Offset(5.2f, -20.1f), Offset(5f, -20f))))
    }

    @Test
    fun `a scribble of any length is short enough to be read back`() {
        val scribble = List(300_000) { Offset(if (it % 2 == 0) 0f else 100f, it / 10f) }
        val path = strokePathOf(scribble)
        assertTrue(path.size <= 2 * LyricMark.MAX_POINT_COUNT)
        assertEquals(listOf(0, 0), path.take(2))
    }

    @Test
    fun `a scribble takes time in proportion to its length`() {
        assertTakesTimeInProportion(
            wholeSize = 64_000,
            inputOf = { size -> List(size) { Offset(if (it % 2 == 0) 0f else 100f, it / 10f) } },
            read = { strokePathOf(it) },
        )
    }
}
