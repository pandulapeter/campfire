/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable

/**
 * Bars the song holds that a part could be played over: the grid's [environment], titled as its head is ([title]), and
 * how many chords differ under it ([differences]), null where the part's chords match it
 * ([com.pandulapeter.campfire.chordpro.grid.LyricSection.matchingGrids]) rather than come close to it
 * ([com.pandulapeter.campfire.chordpro.grid.LyricSection.similarGrids]).
 */
@Immutable
internal data class OfferedBars(val environment: Int, val title: String, val differences: Int?) {

    val isMatching get() = differences == null
}

/**
 * Add backing as a part's head offers it: the [bars] it could be played over, matching ones first, then the closest, one
 * taken by [onBarsTaken] (by environment), and new bars of its own chords ([onNewBars], with the name asked for them),
 * offered only where none match, since a write of new bars plays a matching grid where the song holds one. The bars are
 * worked out ([barsOf]) only once the offer is taken up, as trying every grid against the part is too costly for every
 * keystroke.
 */
@Stable
internal class BackingOffer(
    barsOf: () -> List<OfferedBars>,
    val onNewBars: (label: String) -> Unit,
    val onBarsTaken: (environment: Int) -> Unit,
) {

    val bars: List<OfferedBars> by lazy(barsOf)

    val isNewBarsOffered get() = bars.none { it.isMatching }
}
