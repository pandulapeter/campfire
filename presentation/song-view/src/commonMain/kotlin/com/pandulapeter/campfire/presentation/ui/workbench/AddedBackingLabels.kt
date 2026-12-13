/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels

/**
 * The label a grid Add backing writes for each lyric section of [reading] that is no recall takes, in the order they are
 * sung ([withBackingAddedEverywhere]): the section as the Visual pane heads it, its name else its place ("Verse 2",
 * "Section 3"), as the head's own chip labels one.
 */
@Composable
fun addedBackingLabelsOf(reading: BackingDraftReading): List<String> {
    val names = rememberDefaultSectionLabels()
    val parts = remember(reading, names) {
        songChartPartsOf(ChordProSongBlocks.blocksOf(reading.text), lane = null, reading.lyricSections, reading.song, names, suggestions = emptyList(), gridNames = emptyMap())
    }
    return reading.lyricSections.filterNot { it.isRecall }.map { sungPartLabelOf(parts, it.section) }
}
