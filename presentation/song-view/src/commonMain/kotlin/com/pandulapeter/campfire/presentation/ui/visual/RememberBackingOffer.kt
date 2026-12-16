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
import com.pandulapeter.campfire.presentation.ui.chart.OfferedBars
import com.pandulapeter.campfire.presentation.ui.chart.sungChoicesOf

/**
 * Add backing for the part at [block], the lyric section [lyric] headed [title]: the bars on [lane] it could be played
 * over ([offeredBarsOf] of the section as [VisualSongActions.matchedSectionOf] matches it, found by [names], titled by
 * [gridTitles]), or new bars labelled by that title.
 */
@Composable
internal fun rememberBackingOffer(
    actions: VisualSongActions,
    block: Int,
    lyric: LyricSection,
    title: String,
    lane: ChordLane?,
    names: Map<Int, String>,
    gridTitles: Map<Int, String>,
): BackingOffer = remember(actions, block, lyric, title, lane, names, gridTitles) {
    BackingOffer(
        barsOf = { lane?.let { offeredBarsOf(actions.matchedSectionOf(lyric), it, names, gridTitles) }.orEmpty() },
        onNewBars = { label -> actions.onBackingAdded(block, lyric.section, label, null) },
        onBarsTaken = { environment -> actions.onBackingAdded(block, lyric.section, title, environment) },
    )
}

/**
 * The bars on [lane] Add backing offers [lyric] as the part's sheet lists them ([sungChoicesOf]): those its chords match,
 * fewest passes first, then those they come close to, closest first; never the rest, which would play other chords.
 */
internal fun offeredBarsOf(lyric: LyricSection, lane: ChordLane, names: Map<Int, String>, gridTitles: Map<Int, String>) =
    sungChoicesOf(lyric, lane, names, gridTitles).mapNotNull { choice ->
        when {
            choice.matchingTimes != null -> OfferedBars(choice.environment, choice.title, differences = null)
            choice.differences != null -> OfferedBars(choice.environment, choice.title, choice.differences)
            else -> null
        }
    }
