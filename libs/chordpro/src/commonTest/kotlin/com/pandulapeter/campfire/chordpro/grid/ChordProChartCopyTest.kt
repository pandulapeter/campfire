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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProChartCopyTest {

    @Test
    fun `a song’s chart is its key and timing and its grids as written and nothing else`() {
        val song = listOf(
            "{title: Song}",
            "{key: Am}",
            "{tempo: 96}",
            "{time: 4/4}",
            "{x_campfire_style: Folk}",
            "{x_campfire_start_of_style: label=\"Folk\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_style}",
            "",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_hidden}",
            "| Am . . . | C . . . |",
            "{end_of_grid}",
            "",
            "{x_campfire_over: label=\"Intro\"}",
            "[Am]Words [C]here",
            "",
            "{time: 3/4}",
            "{start_of_grid: label=\"Waltz\"}", "{x_campfire_style: Folk}",
            "| F . . | G . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        val expected = listOf(
            "{key: Am}",
            "{tempo: 96}",
            "{time: 4/4}",
            "",
            "{start_of_grid: label=\"Intro\"}",
            "| Am . . . | C . . . |",
            "{end_of_grid}",
            "",
            "{time: 3/4}",
            "{start_of_grid: label=\"Waltz\"}",
            "| F . . | G . . |",
            "{end_of_grid}",
            "",
        ).joinToString("\n")
        assertEquals(expected, ChordProChartCopy.chartOf(song, key = "Am"))
    }

    @Test
    fun `a chart is named in the standard notation whatever the lyrics left behind say of the song’s own`() {
        val grid = "{start_of_grid}\n| B | F |\n{end_of_grid}\n"
        assertEquals("{start_of_grid}\n| Bb | F |\n{end_of_grid}\n", ChordProChartCopy.chartOf("[H]Words\n\n$grid", key = null))
        assertEquals(grid, ChordProChartCopy.chartOf("[C]Words\n\n$grid", key = null))
    }

    @Test
    fun `a song with no grid has no chart and a grid left open is closed`() {
        assertNull(ChordProChartCopy.chartOf("{title: A}\n[G]Words\n", key = null))
        assertEquals("{start_of_grid}\n| G |\n{end_of_grid}\n", ChordProChartCopy.chartOf("{start_of_grid}\n| G |\n", key = null))
    }

    @Test
    fun `only a text naming a grid may hold one`() {
        assertTrue(ChordProChartCopy.mayHoldGrid("{SOG: Intro}\n| G |"))
        assertTrue(ChordProChartCopy.mayHoldGrid("{Start_Of_Grid}"))
        assertFalse(ChordProChartCopy.mayHoldGrid("{title: Soggy}\n[G]Words"))
    }
}
