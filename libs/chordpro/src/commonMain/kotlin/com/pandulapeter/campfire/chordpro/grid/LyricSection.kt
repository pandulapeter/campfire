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

import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * A lyric section of a song as [ChordProSungSections.sectionsOf] lists it: one holding lyrics and no grid line, which may
 * be sung over a grid, or a recall of such a chorus.
 *
 * @param section Which section of the file it is (a recall: the chorus it repeats), counted from 0 over every section the
 *   file writes once, grids' and empty ones' included: what [ChordProSungSections.withSungOver] takes.
 * @param label The label the song gives it (a recall's own, else its chorus's), or null where it gives none.
 * @param lines The chords of each of its lines that have any, in order, as written (annotations and marks left out).
 * @param sungOver What its `{x_campfire_bars}` says, or null where it has none.
 * @param grid The environment of the grid [sungOver] names, or null where it names none that is there.
 * @param matchingGrids The environments of the song's grids (hidden ones included) whose chord changes are [lines]'
 *   chords one to one ([ChordProSungBars]): the grids it can be sung over with its chords lit.
 * @param gridsBefore How many of the song's grids are written before it, which places it among them in the song's order.
 */
public data class LyricSection(
    val section: Int,
    val type: SectionType,
    val label: String?,
    val isRecall: Boolean,
    val lines: List<List<String>>,
    val sungOver: SungOver?,
    val grid: Int?,
    val matchingGrids: List<Int>,
    val gridsBefore: Int,
)
