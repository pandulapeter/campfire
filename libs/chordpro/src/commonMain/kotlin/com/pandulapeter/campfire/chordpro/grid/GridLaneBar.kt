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
 * One written bar of a grid's chord lines, as a chord lane shows and edits it ([ChordProGridWriter]).
 */
public data class GridLaneBar(
    /** The bar's line in its grid, strum rows counted: [GridPlayedBar.line], so a heard bar lights its lane bar. */
    val line: Int,
    /** The bar's index on its line: [GridPlayedBar.bar]. */
    val bar: Int,
    /**
     * The bar's cells, which divide it evenly, each its chords: one, several for a cell split into equal parts (`C~G`),
     * none for a cell holding the chord before (`.`, `/`, a `%` among other cells). Empty for a bar with no cells of its
     * own: an empty one, a `%` or a `%%`, and the bar a `%%` covers ([written] tells which).
     */
    val cells: List<List<String>>,
    /** The bar as written, with its bar lines, its volta, and its repeat sign, for drawing. */
    val written: GridWrittenBar,
)
