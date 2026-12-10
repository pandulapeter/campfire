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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StepGridResolutionsTest {

    /** A style read from its lines, as the draft holds one. */
    private fun style(vararg tracks: String, time: String = "4/4") = ChordProBacking.stylesIn(
        (listOf("{x_campfire_start_of_groove: label=\"Test\" time=\"$time\"}") + tracks.map { "{x_campfire_track: $it}" }).joinToString("\n"),
    ).single()

    @Test
    fun `a style written in quarters opens on quarters as written`() {
        val grid = stepGridOf(style("bass: R . 5 .", "guitar: . x . x"))
        assertEquals(4, grid.steps)
        assertEquals(listOf(1, 2, 3, 4), grid.resolutions.map { it.perQuarter })
        assertEquals(listOf(4, 8, 12, 16), grid.resolutions.map { it.steps })
    }

    @Test
    fun `a compound meter offers its own steps named by the quarter note`() {
        val grid = stepGridOf(style("kick: x . . x . .", time = "6/8"))
        assertEquals(listOf(6 to 2, 9 to 3, 12 to 4), grid.resolutions.map { it.steps to it.perQuarter })
    }

    @Test
    fun `a meter that allows one resolution offers no choice`() {
        assertTrue(stepGridOf(style("kick: x . . . .", time = "5/16")).resolutions.isEmpty())
    }

    @Test
    fun `a choice that would drop a sounding step is marked and one that would not is not`() {
        val grid = stepGridOf(style("hat: x x x x x x x x", "bass: R - - - 5 - - -"))
        assertEquals(listOf(true, false, true, false), grid.resolutions.map { it.dropsSoundingStep })
    }

    @Test
    fun `a pick is written as the tracks’ steps and the grid opens on it`() {
        val original = style("bass: R . 5 .", "kick: x . x .")
        val sixteenths = original.atResolution(16)
        assertEquals(16, stepGridOf(sixteenths).steps)
        assertEquals(original, sixteenths.atResolution(4))
    }
}
