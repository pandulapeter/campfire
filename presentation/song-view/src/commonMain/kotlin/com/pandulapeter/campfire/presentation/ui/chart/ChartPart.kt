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
 * A part of a song as the chart of the editor's Backing pane lists it, in the order the song is sung: a grid section of
 * the lane, drawn with its bars, or a lyric section, a row saying what plays under it.
 */
@Immutable
sealed interface ChartPart {

    /** The lane's section at [section], its index among [ChordLane.sections]. */
    data class Grid(val section: Int) : ChartPart

    /** A lyric section ([LyricSection]), never a recall, which follows its chorus and is edited there. */
    data class Sung(val lyric: LyricSection) : ChartPart
}

/**
 * The parts of a song in order: the [lane]'s sections, each lyric section of [lyrics] placed before the first grid written
 * after it ([LyricSection.gridsBefore]). A recall is left out: it plays what its chorus plays, and the chorus's row edits
 * both. With no lyric section this is the lane's sections alone, as the Backing screen's draft has them.
 */
fun chartPartsOf(lane: ChordLane, lyrics: List<LyricSection>): List<ChartPart> {
    val sung = lyrics.filterNot { it.isRecall }
    val parts = mutableListOf<ChartPart>()
    var next = 0
    lane.sections.forEachIndexed { index, section ->
        while (next < sung.size && sung[next].gridsBefore <= section.environment) parts += ChartPart.Sung(sung[next++])
        parts += ChartPart.Grid(index)
    }
    sung.drop(next).forEach { parts += ChartPart.Sung(it) }
    return parts
}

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
