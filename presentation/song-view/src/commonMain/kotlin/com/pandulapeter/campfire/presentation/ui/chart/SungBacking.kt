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
 * null for no backing (none named, or a name no grid answers to), [times] passes of it in a row ([LyricSection.times]),
 * [writtenTimes] being its directive's `times`, null where it writes none and plays as many as its chords take; [ordinal]
 * names its play while it is heard. Sung over a tab instead, [tab] is its environment, [grid] null, [times] the times
 * through it.
 */
@Immutable
data class SungBacking(val grid: Int?, val times: Int, val writtenTimes: Int?, val ordinal: Int?, val tab: Int? = null) {

    /** What it is sung over, null for nothing ([SungTarget]: the environment of the lane's section or of the tab). */
    fun targetOn(lane: ChordLane): SungTarget? = tab?.let { SungTarget(it, isTab = true) } ?: grid?.let { SungTarget(lane.sections[it].environment, isTab = false) }
}

/** What plays under [lyric], as its row says it ([SungBacking]), on [lane]. */
fun sungBackingOf(lyric: LyricSection, lane: ChordLane): SungBacking {
    val grid = lyric.grid?.let { environment -> lane.sections.indexOfFirst { it.environment == environment } }?.takeIf { it >= 0 }
    val tab = lyric.tab.takeIf { grid == null }
    val sungOver = lyric.sungOver?.takeIf { grid != null || tab != null }
    return SungBacking(
        grid = grid,
        times = if (sungOver == null) 1 else lyric.times,
        writtenTimes = sungOver?.times,
        ordinal = sungOver?.ordinal,
        tab = tab,
    )
}

/**
 * Whether Add backing is offered for this section: it holds chords, plays nothing, and is no recall, which plays what
 * its chorus plays, so the chorus is given backing for both.
 */
fun LyricSection.canBeGivenBacking() = !isRecall && lines.isNotEmpty() && grid == null && tab == null
