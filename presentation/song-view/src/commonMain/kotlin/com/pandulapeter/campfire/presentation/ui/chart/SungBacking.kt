/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.LyricSection

/**
 * What a lyric section's row says plays under it: the lane's section at [grid] (its index among [ChordLane.sections]),
 * null for no backing (none named, or a name no grid answers to), [times] in a row, in [groove] where its directive names
 * one; [ordinal] names its play while it is heard.
 */
@Immutable
data class SungBacking(val grid: Int?, val times: Int, val groove: String?, val ordinal: Int?)

/** What plays under [lyric], as its row says it ([SungBacking]), on [lane]. */
fun sungBackingOf(lyric: LyricSection, lane: ChordLane): SungBacking {
    val grid = lyric.grid?.let { environment -> lane.sections.indexOfFirst { it.environment == environment } }?.takeIf { it >= 0 }
    val sungOver = lyric.sungOver?.takeIf { grid != null }
    return SungBacking(grid = grid, times = sungOver?.times ?: 1, groove = sungOver?.groove, ordinal = sungOver?.ordinal)
}
