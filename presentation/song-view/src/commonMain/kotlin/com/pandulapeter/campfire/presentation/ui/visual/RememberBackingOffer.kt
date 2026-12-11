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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.presentation.ui.chart.BackingOffer
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SimilarBars
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf

/**
 * Add backing for the part at [block], the lyric section [lyric] headed [title]: new bars labelled by that title, or the
 * bars on [lane] its chords come close to, each titled as its head is ([gridTitles]).
 */
@Composable
internal fun rememberBackingOffer(
    actions: VisualSongActions,
    block: Int,
    lyric: LyricSection,
    title: String,
    lane: ChordLane?,
    gridTitles: Map<Int, String>,
): BackingOffer {
    val similar = lyric.similarGrids.mapNotNull { grid ->
        val index = lane?.sections?.indexOfFirst { it.environment == grid.environment }?.takeIf { it >= 0 } ?: return@mapNotNull null
        SimilarBars(grid.environment, sectionTitleOf(lane.sections[index], index, gridTitles), grid.differences)
    }
    return remember(actions, block, lyric.section, title, similar) {
        BackingOffer(
            similar = similar,
            onNewBars = { actions.onBackingAdded(block, lyric.section, title, null) },
            onSimilarBars = { environment -> actions.onBackingAdded(block, lyric.section, title, environment) },
        )
    }
}
