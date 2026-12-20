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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.NamedPart
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels

/**
 * The label a grid Add backing writes for each of [parts] ([addedBackingPartsOf]), in the order they are sung
 * ([withBackingAddedEverywhere]): the section as the Visual pane heads it, its name else its place ("Verse 2",
 * "Section 3"), as the head's own chip labels one.
 */
@Composable
fun addedBackingLabelsOf(parts: List<NamedPart>): List<String> = parts.map { sungPartLabelOf(it) }

/**
 * Each lyric section of [reading] that is no recall, as the Visual pane heads it in the [names] of the interface's
 * language, in the order they are sung: what Add backing labels its grids by ([addedBackingLabelsOf]).
 */
fun addedBackingPartsOf(reading: BackingDraftReading, names: DefaultSectionLabels): List<NamedPart> {
    val parts = songChartPartsOf(reading.blocks, lane = null, reading.lyricSections, reading.song, names, suggestions = emptyList(), gridNames = emptyMap())
    return reading.lyricSections.filterNot { it.isRecall }.map { parts.namedPartOf(it.section) }
}
