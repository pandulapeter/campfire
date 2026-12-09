/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/**
 * The lane's sections the grids [part] draws on the Visual pane: all of them, but where the backing is not shown
 * ([isBackingShown] false) those hidden from the song, which only the backing plays.
 */
internal fun shownSectionsOf(part: SongPart.Grids, lane: ChordLane, isBackingShown: Boolean): List<Int> =
    if (isBackingShown) part.sections else part.sections.filterNot { lane.sections.getOrNull(it)?.isHidden == true }

/** The blocks of the [parts] the Visual pane draws, in order: every one but a block of grids that draws none. */
internal fun shownBlocksOf(parts: List<SongPart>, lane: ChordLane?, isBackingShown: Boolean): List<Int> = parts
    .filter { part -> part !is SongPart.Grids || lane == null || shownSectionsOf(part, lane, isBackingShown).isNotEmpty() }
    .map { it.block }

/**
 * How many blocks the part at [block] moves to take the place of the part drawn [offset] places from it among the
 * [shownBlocks], so that a move or drag over a part not drawn passes it too and the text keeps the order the pane shows;
 * null where no part is drawn there (or the part itself is not).
 */
internal fun blockOffsetOf(shownBlocks: List<Int>, block: Int, offset: Int): Int? {
    val place = shownBlocks.indexOf(block).takeIf { it >= 0 } ?: return null
    return shownBlocks.getOrNull(place + offset)?.minus(block)
}
