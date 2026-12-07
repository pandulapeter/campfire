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
 * One `{start_of_grid}` line as it is written: the label in its left [margin] (`Intro`), its [bars], and what is
 * written after the last of them ([trailing], a repeat count such as `x2`). See [ChordProGridBars].
 */
public data class GridWrittenLine(
    val margin: String?,
    val bars: List<GridWrittenBar>,
    val trailing: String?,
    /** Whether the line is a strum row (`|S`), whose cells are the strokes of the bars of the line above it. */
    val isStrumRow: Boolean,
    /** Whether the line is drawn with its bar lines, which a strum row opened by a lowercase `|s` is not. */
    val hasBarLines: Boolean,
)
