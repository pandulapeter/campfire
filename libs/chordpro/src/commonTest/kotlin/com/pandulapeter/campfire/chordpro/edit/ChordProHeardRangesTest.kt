/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProHeardRangesTest {

    private val style = listOf(
        "{x_campfire_backing: Rock}",
        "{x_campfire_start_of_groove: label=\"Rock\" time=\"4/4\"}",
        "{x_campfire_track: kick:   x . x . | X . x x}",
        "{x_campfire_track: # kick: q}",
        "  {x_campfire_track: rhythm guitar: R - 5 ~}",
        "{x_campfire_track: bass:   strum}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Pop\"}",
        "{x_campfire_track: hat: x x x x}",
        "{x_campfire_end_of_groove}",
    ).joinToString("\n")

    @Test
    fun `every bar the playback hears is found where it is written`() {
        val text = "{title: Song}\n{start_of_grid: label=\"Verse\"}\n|: G . | C D :| x2\n\n|S d u d u |\n| Em |\n{end_of_grid}\n" +
            "{start_of_grid}\n{end_of_grid}\n{sog}\nA | % | |\n{eog}"
        val ranges = ChordProHeardRanges.of(text, styleName = null)
        val heard = ChordProGrids.gridsOf(ChordProParser.parse(text)).flatMap { grid -> grid.bars.map { grid.environment to it } }
        val written = heard.map { (environment, bar) -> ranges.barRange(environment, bar.line, bar.bar)?.let(text::substring) }
        assertEquals(listOf(" G . ", " C D ", " G . ", " C D ", " Em ", "A ", " % ", " "), written)
    }

    @Test
    fun `a bar the text does not write has no range`() {
        val ranges = ChordProHeardRanges.of("{start_of_grid}\n| G |\n{end_of_grid}", styleName = null)
        assertNull(ranges.barRange(environment = 0, line = 0, bar = 1))
        assertNull(ranges.barRange(environment = 1, line = 0, bar = 0))
    }

    @Test
    fun `the steps are those of the style named and numbered as the player numbers its tracks`() {
        val ranges = ChordProHeardRanges.of(style, styleName = "Rock")
        val steps = ranges.tracks.map { track -> track.map { bar -> bar.map(style::substring) } }
        assertEquals(
            listOf(
                listOf(listOf("x", ".", "x", "."), listOf("X", ".", "x", "x")),
                listOf(listOf("R", "-", "5", "~")),
                emptyList(),
            ),
            steps,
        )
    }

    @Test
    fun `a style the text does not write or none lights no step`() {
        assertEquals(emptyList(), ChordProHeardRanges.of(style, styleName = "Jazz").tracks)
        assertEquals(emptyList(), ChordProHeardRanges.of(style, styleName = null).tracks)
        assertEquals(listOf(listOf(listOf("x", "x", "x", "x"))), ChordProHeardRanges.of(style, styleName = "Pop").tracks.map { it.map { bar -> bar.map(style::substring) } })
    }

    @Test
    fun `a line continued over several keeps the place of the lines after it but has no range`() {
        val text = "{start_of_grid}\n| G | \\\n C |\n| D |\n{end_of_grid}"
        val ranges = ChordProHeardRanges.of(text, styleName = null)
        assertNull(ranges.barRange(environment = 0, line = 0, bar = 0))
        assertEquals(" D ", ranges.barRange(environment = 0, line = 1, bar = 0)?.let(text::substring))
    }

    @Test
    fun `reading the ranges takes time in proportion to the text`() {
        fun text(size: Int) = buildString {
            append(style).append('\n')
            while (length < size) append("{start_of_grid}\n|: G . | C D :| x2\n|S d u d u |\n{end_of_grid}\n")
        }
        assertTakesTimeInProportion(wholeSize = 400_000, inputOf = ::text) { ChordProHeardRanges.of(it, styleName = "Rock") }
    }
}
