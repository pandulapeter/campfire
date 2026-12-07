/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProGridWriter
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar

/**
 * The draft's chord lane: the written bars of its grid ([bars], as `ChordProGridWriter` reads and edits them), and the
 * bars in the order they are heard, by which the bar the loop plays is found among the written ones.
 */
@Immutable
internal data class ChordLane(
    val environment: Int,
    val bars: List<GridLaneBar>,
    private val heard: List<GridPlayedBar>,
) {

    /**
     * The index among [bars] of the bar heard at the loop's bar [loopBar]: the arranger plays the heard bars round from
     * the loop's first, and a bar a `%` or a `%%` plays again is the sign's, so the sign's bar is lit. Null where nothing
     * is heard.
     */
    fun litBarOf(loopBar: Int): Int? {
        if (heard.isEmpty()) return null
        val played = heard[loopBar.mod(heard.size)]
        return bars.indexOfFirst { it.line == played.line && it.bar == played.bar }.takeIf { it >= 0 }
    }

    /** The text with the bar at [index] holding [cells], an edit of the bar's own. */
    fun withBar(text: String, index: Int, cells: List<List<String>>) =
        bars.getOrNull(index)?.let { ChordProGridWriter.withBar(text, environment, it.line, it.bar, cells) } ?: text

    /** The text with a copy of the bar at [index] after it, its cells as they are written. */
    fun withBarRepeated(text: String, index: Int) =
        bars.getOrNull(index)?.let { ChordProGridWriter.withBarAdded(text, environment, it.line, it.bar + 1, it.cells) } ?: text

    /**
     * The text with a bar added after the last, on its line, holding the chord the lane ends on: a new bar goes on
     * with what was playing, rather than as a silence nobody asked for.
     */
    fun withBarAdded(text: String): String {
        val last = bars.lastOrNull() ?: return text
        val cells = listOf(listOfNotNull(chordBefore(bars, bars.size, 0)))
        return ChordProGridWriter.withBarAdded(text, environment, last.line, bars.count { it.line == last.line }, cells)
    }

    /** The text without the bar at [index]; the writer keeps the grid's last bar. */
    fun withBarRemoved(text: String, index: Int) =
        bars.getOrNull(index)?.let { ChordProGridWriter.withBarRemoved(text, environment, it.line, it.bar) } ?: text
}

/**
 * The chord lane of [text]'s first grid, or null where it has none. A grid where nothing sounds, which no backing plays,
 * is still the lane's, so that a chord can be picked into it again.
 */
internal fun chordLaneOf(text: String): ChordLane? {
    val grid = ChordProGrids.gridsOf(ChordProParser.parse(text)).firstOrNull()
    val environment = grid?.environment ?: 0
    val bars = ChordProGridWriter.barsOf(text, environment).takeIf { it.isNotEmpty() } ?: return null
    return ChordLane(environment = environment, bars = bars, heard = grid?.bars.orEmpty())
}
