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

/** One grid of a text as a named section of a chart ([ChordProGridSections]). */
public data class GridSection(
    /** The grid's environment, as [PlayableGrid.environment] numbers it. */
    val environment: Int,
    /** The name its `{start_of_grid}` gives it, or null where it gives none. */
    val label: String?,
    /** Its written bars, as [ChordProGridWriter.barsOf] gives them, a bar's line saying which row of the chart it is on. */
    val bars: List<GridLaneBar>,
    /**
     * How many times it plays, as its repeat signs around it say; null where it writes repeats of its own (one inside it,
     * a volta), which a number of passes cannot say and [ChordProGridSections.withPasses] leaves as written.
     */
    val passes: Int?,
    /**
     * The style it plays, as its style line names it ([ChordProGridSections.withSectionStyle]): a style's name or a built-in's
     * id, or null where it names none and plays the song's.
     */
    val styleName: String? = null,
    /** Whether an `{x_campfire_hidden}` line hides it ([ChordProGridSections.withHidden]): lent to lyric sections, never drawn or played by itself. */
    val isHidden: Boolean = false,
    /** The selector its start line is written with (`guitar` for `{start_of_grid-guitar}`, see `ChordProConditionals.selectorOn`), or null for none. */
    val selector: String? = null,
)
