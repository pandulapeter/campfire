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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_hidden
import com.pandulapeter.campfire.presentation.resources.backing_hidden_unsung
import com.pandulapeter.campfire.presentation.resources.song_details_tempo

/** A grid's section as [LaneSection] draws it, the bar heard and its pass read once for every section ([lit]). */
@Composable
internal fun LaneSection(
    lane: ChordLane,
    index: Int,
    songParts: SongChartParts?,
    songGroove: String?,
    isBackingShown: Boolean,
    lit: LitPlace,
    headModifier: Modifier,
    handleModifier: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
) = LaneSection(
    lane = lane,
    index = index,
    songParts = songParts,
    songGroove = songGroove,
    isBackingShown = isBackingShown,
    readLitBar = { lit.bar },
    readLitPass = { lit.pass },
    headModifier = headModifier,
    handleModifier = handleModifier,
    isReorderable = isReorderable,
    notation = notation,
    onBarClicked = onBarClicked,
    onBarAdded = onBarAdded,
    onSectionClicked = onSectionClicked,
)

/**
 * A grid's section: its head, then its bars. Without the backing ([isBackingShown] false, a song's grid on the Visual
 * pane) its head names no groove, no tempo or time signature of its own, and nothing of what is sung over it. The bar
 * heard ([readLitBar], among the lane's bars) and its pass ([readLitPass]) are read here, each section deriving whether
 * it holds that bar, so that a beat recomposes only the section it lights and the one it leaves, never the whole lane.
 */
@Composable
internal fun LaneSection(
    lane: ChordLane,
    index: Int,
    songParts: SongChartParts?,
    songGroove: String?,
    isBackingShown: Boolean,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    headModifier: Modifier,
    handleModifier: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
) {
    val section = lane.sections[index]
    val currentReadLitBar by rememberUpdatedState(readLitBar)
    val currentReadLitPass by rememberUpdatedState(readLitPass)
    val litBar by remember(lane, index) { derivedStateOf { currentReadLitBar()?.takeIf { lane.sectionOf(it) == index } } }
    val litPass by remember(lane, index) { derivedStateOf { if (litBar == null) null else currentReadLitPass() } }
    val isLit = litBar != null
    SectionHead(
        modifier = headModifier,
        handleModifier = handleModifier,
        title = sectionTitleOf(section, index),
        passes = section.passes,
        groove = section.groove?.takeUnless { it == songGroove || !isBackingShown },
        timing = sectionTimingOf(lane.timings.getOrNull(section.environment)).takeIf { isBackingShown },
        litPass = litPass,
        isLit = isLit,
        isReorderable = isReorderable,
        isHidden = section.isHidden,
        notes = if (section.isHidden) {
            hiddenNotesOf(isUnsung = isBackingShown && (songParts == null || section.environment !in songParts.sungGrids))
        } else {
            emptyList()
        },
        onEdit = { onSectionClicked(index) },
    )
    SectionBars(
        section = section,
        firstBar = lane.firstBarOf(index),
        litBar = litBar,
        notation = notation,
        onBarClicked = onBarClicked,
        onBarAdded = { onBarAdded(index) },
    )
}

/** What a hidden grid's head says: that the song does not show it, and where nothing is sung over it ([isUnsung]), that too. */
@Composable
private fun hiddenNotesOf(isUnsung: Boolean) = listOfNotNull(
    stringResource(Res.string.backing_hidden),
    stringResource(Res.string.backing_hidden_unsung).takeIf { isUnsung },
)

/**
 * What a section's head says of its own tempo and time signature (`{tempo}` and `{time}` lines standing before it), as
 * the dock names a tempo: "90 BPM · 3/4"; null where it has neither, playing on in the one before it.
 */
@Composable
private fun sectionTimingOf(timing: GridSectionTiming?): String? {
    if (timing == null) return null
    val tempo = timing.tempo?.takeIf { timing.hasOwnTempo }?.let { stringResource(Res.string.song_details_tempo, it) }
    val time = timing.time?.takeIf { timing.hasOwnTime }
    return listOfNotNull(tempo, time).takeIf { it.isNotEmpty() }?.joinIsolated(" · ")
}
