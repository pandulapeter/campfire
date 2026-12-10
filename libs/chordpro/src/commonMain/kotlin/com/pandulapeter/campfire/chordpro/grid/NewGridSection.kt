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

/** A section of a chart to be written ([ChordProGridSections.withChartInserted]): its name, its bars, and its rows. */
public data class NewGridSection(
    /** The name its `{start_of_grid}` is to give it, or null for none. */
    val label: String?,
    /** Its bars, each its cells, each a cell's chords ([GridLaneBar.cells]). */
    val bars: List<List<List<String>>>,
    /**
     * How many of [bars] each row holds, in order, or null for [ChordProGridSections.ROW_BARS] to a row. Bars past the
     * rows' sum go on in rows of [ChordProGridSections.ROW_BARS], and a row of none is written as no row.
     */
    val rows: List<Int>? = null,
    /** Whether an `{x_campfire_hidden}` line hides it ([GridSection.isHidden]): a progression lent to the lyric sections sung over it. */
    val isHidden: Boolean = false,
)
