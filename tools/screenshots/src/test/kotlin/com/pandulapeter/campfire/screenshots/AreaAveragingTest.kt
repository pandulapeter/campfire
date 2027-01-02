/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AreaAveragingTest {

    @Test
    fun `every thin line keeps its ink wherever it falls between the reduced rows`() {
        val height = 340
        val targetHeight = 100
        (0 until height).forEach { line ->
            val pixels = IntArray(4 * height) { if (it / 4 == line) BLACK else WHITE }
            val reduced = averageAreas(pixels = pixels, width = 4, height = height, targetWidth = 2, targetHeight = targetHeight)
            val ink = (0 until targetHeight).sumOf { 255 - (reduced[it * 2] and 0xFF) }
            assertTrue(abs(ink - 255 * targetHeight / height) <= 1, "The line at $line left $ink.")
        }
    }

    @Test
    fun `a picture of one color keeps it`() {
        val reduced = averageAreas(pixels = IntArray(70) { COLOR }, width = 10, height = 7, targetWidth = 3, targetHeight = 2)
        assertEquals(List(6) { COLOR }, reduced.toList())
    }

    private companion object {
        const val BLACK = 0xFF shl 24
        const val WHITE = -1
        const val COLOR = (0xFF shl 24) or 0x5B4BC4
    }
}
