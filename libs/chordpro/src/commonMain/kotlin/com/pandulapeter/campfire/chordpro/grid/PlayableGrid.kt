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

import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * One `{start_of_grid}` … `{end_of_grid}` environment of a song as one grid to play, see [ChordProGrids].
 *
 * A bar of [bars] is matched to the bar the song view draws by [environment] (the drawn line's
 * [ChordProLine.Grid.environment]), [GridPlayedBar.line] (its [ChordProLine.Grid.line]), and [GridPlayedBar.bar] (the
 * bar's index among the bars [ChordProGridBars] reads on that line), which no cutting of the song into runs or sections
 * changes.
 */
public data class PlayableGrid(
    /** Which `{start_of_grid}` of the song this is, counted from 0: [ChordProLine.Grid.environment]. */
    val environment: Int,
    /** The label of the environment (`{start_of_grid: Intro}`), or null where it has none. */
    val label: String?,
    /** Every line of the environment, in order, whatever blank lines, directives, or sections stand among them. */
    val lines: List<ChordProLine.Grid>,
    /**
     * The `{tempo}` and `{time}` in force at the grid's first line, as the file writes them, null where the song names
     * none: the grid plays in one of each, so one written among its lines changes nothing heard.
     */
    val tempo: String?,
    val time: String?,
    /**
     * The grid's bars in the order they are heard, never empty: a grid with no bar is no playable grid; one where no chord
     * sounds is its bars, silent.
     */
    val bars: List<GridPlayedBar>,
    /** Whether an `{x_campfire_hidden}` line hides it ([ChordProLine.Grid.isHidden]): it plays only where a lyric section is sung over it. */
    val isHidden: Boolean = false,
    /**
     * The bars of one pass of the grid, what a lyric section sung over it plays per `times`: the first of the passes its
     * outer repeat signs or count say (`GridSectionPasses.passesOf`: `|: … :|` is two), or [bars] whole where the grid
     * writes its repeats otherwise (one inside it, a volta), which no number of passes says.
     */
    val pass: List<GridPlayedBar> = bars,
    /**
     * How many times the grid writes its shortest run of bars out in a row with no repeat sign (`GridFolds.foldsOf`), 1
     * where it does not: what it can be folded into a repeat of, for a part playing the run fewer times than it is written.
     */
    val folds: Int = 1,
)

/** [PlayableGrid.bars] played [times] times in a row, cut at the most bars a grid is heard for. */
internal fun PlayableGrid.barsPlayed(times: Int): List<GridPlayedBar> = bars.repeated(times)

/** [times] passes of the grid ([PlayableGrid.pass]) in a row, cut at the most bars a grid is heard for. */
internal fun PlayableGrid.passesPlayed(times: Int): List<GridPlayedBar> = pass.repeated(times)

/** [times] rounds of the run the grid writes out [PlayableGrid.folds] times: its passes once it is folded. */
internal fun PlayableGrid.runsPlayed(times: Int): List<GridPlayedBar> = bars.subList(0, bars.size / folds).repeated(times)

private fun List<GridPlayedBar>.repeated(times: Int) =
    if (times <= 1) this else List(times) { this }.asSequence().flatten().take(ChordProGridPlayback.MAX_BARS).toList()
