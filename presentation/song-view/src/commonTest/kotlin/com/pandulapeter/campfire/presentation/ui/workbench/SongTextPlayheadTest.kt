/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import kotlin.test.Test
import kotlin.test.assertEquals

class SongTextPlayheadTest {

    private val text = listOf(
        "{title: Paper boats}",
        "",
        "{start_of_grid: label=\"Intro\"}",
        "| G | C |",
        "{end_of_grid}",
        "",
        "{start_of_verse}",
        "{x_campfire_over: Intro}",
        "[G]Paper boats on the river",
        "[C]Lanterns on the water",
        "{end_of_verse}",
    ).joinToString("\n")

    private val ranges = SongTextRanges.of(text)

    private fun lit(songBar: Int, fraction: Double = 0.0) =
        songTextHighlightsOf(ranges, HeardStep(loopBar = songBar, barIntoSection = 0, step = 0), songBar = songBar, fraction = fraction, lightsTracks = false)
            .bar?.let(text::substring)

    @Test
    fun `a grid heard at its own place lights the bar written there`() {
        assertEquals(" G ", lit(songBar = 0))
        assertEquals(" C ", lit(songBar = 1))
    }

    @Test
    fun `a section sung over a grid lights the line sung rather than the grid’s bar`() {
        assertEquals("[G]Paper boats on the river", lit(songBar = 2))
        assertEquals("[C]Lanterns on the water", lit(songBar = 3))
    }
}
