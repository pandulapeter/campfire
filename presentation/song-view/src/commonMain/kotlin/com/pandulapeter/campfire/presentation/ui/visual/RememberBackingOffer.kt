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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.BackingOffer
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.OfferedBars
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.sungChoicesOf

/**
 * Add backing for the part at [block], the lyric section [section] headed [title]: the bars it could be played over
 * ([VisualSongActions.barsOfferedTo]), or new bars labelled by that title.
 */
@Composable
internal fun rememberBackingOffer(actions: VisualSongActions, block: Int, section: Int, title: String): BackingOffer = remember(actions, block, section, title) {
    BackingOffer(
        bars = { actions.barsOfferedTo(section) },
        onNewBars = { label -> actions.onBackingAdded(block, section, label, null) },
        onBarsTaken = { environment -> actions.onBackingAdded(block, section, title, environment) },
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

/** The bars [offeredBarsOf] offers the lyric section [section] of the song [reading] read on [lane], as its [parts] name them. */
internal fun barsOfferedTo(section: Int, reading: BackingDraftReading, lane: ChordLane?, parts: SongChartParts): List<OfferedBars> {
    val lyric = reading.lyricSections.firstOrNull { it.section == section && !it.isRecall } ?: return emptyList()
    return lane?.let { offeredBarsOf(reading.matchedSectionOf(lyric), it, parts.gridNames, parts.gridTitles) }.orEmpty()
}
