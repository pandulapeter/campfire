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
 * Bars the song holds that a part's chords come close to ([com.pandulapeter.campfire.chordpro.grid.LyricSection.similarGrids]):
 * the grid's [environment], titled as its head is ([title]), and how many chords differ ([differences]).
 */
@Immutable
internal data class SimilarBars(val environment: Int, val title: String, val differences: Int)

/**
 * Add backing as a part's head offers it: the [similar] bars it could be played over, closest first, and new bars of its
 * own chords ([onNewBars], which still uses bars matching them where the song has some) or one of the similar ones
 * ([onSimilarBars], by environment) taken.
 */
@Stable
internal class BackingOffer(
    val similar: List<SimilarBars>,
    val onNewBars: () -> Unit,
    val onSimilarBars: (environment: Int) -> Unit,
)
