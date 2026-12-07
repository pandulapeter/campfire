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

import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * One bar of a grid line as it is written: the bar lines on either side of it ([opening], [closing]), the volta its
 * opening bar line numbers it with (`|1`, `:|2`), and its [cells] (chords, beats, repeat signs, strokes, and `/`
 * positions). See [ChordProGridBars].
 */
public data class GridWrittenBar(
    val opening: GridBarLineKind,
    /** The ending the bar is played as, or null where it opens none: a `|0`, and a number past reading, play as no volta. */
    val volta: Int?,
    /** The volta's number as written (`01`), drawn over the bar whether or not it plays as an ending. */
    val voltaLabel: String?,
    val cells: List<GridToken>,
    val closing: GridBarLineKind,
    /**
     * Whether the bar is the empty second bar of a `%%` written in the bar before it, which the sign stands over, so that
     * the bar holds nothing of its own; a `%%` ending a line covers the first bar of the next chord line.
     */
    val isCoveredByRepeat: Boolean = false,
) {

    /** Whether the bar's cells say how long it is, which an empty one and one holding only a repeat sign do not. */
    val isTimed: Boolean get() = cells.isNotEmpty() && repeatedBars == 0

    /** How many bars before it the bar plays again: 1 for a `%` written alone in it, 2 for a `%%`, else 0. */
    val repeatedBars: Int get() = (cells.singleOrNull() as? GridToken.Repeat)?.text?.length ?: 0
}
