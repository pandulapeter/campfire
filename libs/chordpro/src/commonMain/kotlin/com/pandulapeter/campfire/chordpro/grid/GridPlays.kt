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

/**
 * The plays of [grid] a section's chords are matched against ([matchingTimes], [matchingRuns]) and compared with
 * ([SimilarGrids]): 1 to [MatchingGrid.MAX_TIMES] of its passes, and as many rounds of the run it writes out, each read
 * once ([ChordProSungBars.Heard], [SimilarGrids.mergedNamesOf]) as it is first asked for, so that the sections of a song
 * are tried against its grids with each play read once, never once per section.
 */
internal class GridPlays(val grid: PlayableGrid) {

    private val passes = arrayOfNulls<ChordProSungBars.Heard>(MatchingGrid.MAX_TIMES)
    private val runs = arrayOfNulls<ChordProSungBars.Heard>(MatchingGrid.MAX_TIMES)
    private val names = arrayOfNulls<List<String>>(MatchingGrid.MAX_TIMES)

    /** The fewest passes whose bars [written] matches, or null. */
    fun matchingTimes(written: ChordProSungBars.Written): Int? = (1..MatchingGrid.MAX_TIMES).firstOrNull { times ->
        ChordProSungBars.matches(written, passes.heard(times) { grid.passesPlayed(times) })
    }

    /** The fewest rounds of the run the grid writes out ([PlayableGrid.folds]) [written] matches, or null: none where it writes none out. */
    fun matchingRuns(written: ChordProSungBars.Written): Int? = if (grid.folds < 2) {
        null
    } else {
        (1..MatchingGrid.MAX_TIMES).firstOrNull { times -> ChordProSungBars.matches(written, runs.heard(times) { grid.runsPlayed(times) }) }
    }

    /**
     * The fewest passes, else the fewest rounds of the run the grid writes out, whose bars [written] matches ([matchingTimes],
     * [matchingRuns]), or null.
     */
    fun matchOf(written: ChordProSungBars.Written): MatchingGrid? {
        val times = matchingTimes(written)
        val rounds = times ?: matchingRuns(written) ?: return null
        val heard = if (times != null) passes[rounds - 1] else runs[rounds - 1]
        return MatchingGrid(grid.environment, rounds, folds = if (times != null) 1 else grid.folds, isWhole = heard != null && ChordProSungBars.isWhole(written, heard))
    }

    /** The chord names of [times] passes as [SimilarGrids] compares them. */
    fun namesPlayed(times: Int): List<String> = names[times - 1] ?: SimilarGrids.mergedNamesOf(grid.passesPlayed(times)).also { names[times - 1] = it }

    private fun Array<ChordProSungBars.Heard?>.heard(times: Int, bars: () -> List<GridPlayedBar>) =
        this[times - 1] ?: ChordProSungBars.Heard(bars()).also { this[times - 1] = it }
}
