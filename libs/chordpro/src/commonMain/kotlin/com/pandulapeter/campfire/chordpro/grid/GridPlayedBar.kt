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

import com.pandulapeter.campfire.chordpro.model.GridStroke

/**
 * One bar of a grid as it is heard, see [ChordProGridPlayback]: its [chords] in order, whose beats add up to [beats],
 * and the [strokes] of the strum row written under it, or null where none is.
 */
public data class GridPlayedBar(
    val chords: List<GridPlayedChord>,
    val beats: Int,
    val strokes: List<GridPlayedStroke>?,
    /**
     * Where the bar is written, for lighting it while it is heard: the index of its line among the lines the playback
     * was read from (strum rows counted), and of the bar in that line. A bar a `%` or a `%%` plays again is the sign's.
     */
    val line: Int,
    val bar: Int,
)

/**
 * A chord heard for [beats], which a cell of several chords (`C~G`) splits evenly, so it need not be whole. [name] is
 * as the grid writes it, or null where nothing sounds: before the grid's first chord, and for a no chord (`N.C.`).
 */
public data class GridPlayedChord(val name: String?, val beats: Double)

/** A stroke of a strum row, [beat] beats into its bar: a stroke written in a cell of several lands within its beat. */
public data class GridPlayedStroke(val beat: Double, val stroke: GridStroke)
