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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_hidden
import com.pandulapeter.campfire.presentation.resources.backing_hidden_unsung
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import sh.calvin.reorderable.ReorderableColumn

/**
 * The chord lane under the step grid, a chart of the draft's sections: each its name (with the times it plays), its pencil
 * opening its sheet, then its bars a row per written line as a chart prints them, wrapping where the width needs, the bar
 * being heard lit, and Add bar after its last; under them Add section. Its head, the key, is the Backing screen's `BackingChartPart`. A bar is as wide as its names need
 * ([laneBarLayoutOf]), so a name a transposition lengthens widens its bar rather than being cut, and draws the repeat
 * signs on its edges. A bar opens its sheet ([BackingBarSheet]). The bars run from the left in every language, as the
 * step grid's time does, the names, tooltips, and the title in the app's direction. Sections are dragged only where
 * [onSectionMoved] is given: a song's keep their order. On a song ([songParts]) the chart is the song's parts in order,
 * a lyric section a row of its own ([SungPartRow]), under the suggestions to sing sections over a grid they match.
 */
@Composable
fun BackingChordLane(
    modifier: Modifier = Modifier,
    lane: ChordLane,
    songParts: SongChartParts?,
    songGroove: String?,
    sectionDragScroll: SectionDragScroll,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readLitSung: () -> LitSung?,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
    onSungClicked: (section: Int) -> Unit,
    onSuggestionTaken: (environment: Int) -> Unit,
    onSectionAdded: (label: String?) -> Unit,
    onSectionMoved: ((section: Int, offset: Int) -> Unit)?,
) = Column(modifier = modifier.fillMaxWidth()) {
    val lit = LitPlace(lane = lane, bar = readLitBar(), pass = readLitPass())
    val section = @Composable { index: Int, head: Modifier, handle: Modifier, isReorderable: Boolean ->
        LaneSection(
            lane = lane,
            index = index,
            songParts = songParts,
            songGroove = songGroove,
            lit = lit,
            headModifier = head,
            handleModifier = handle,
            isReorderable = isReorderable,
            notation = notation,
            onBarClicked = onBarClicked,
            onBarAdded = onBarAdded,
            onSectionClicked = onSectionClicked,
        )
    }
    if (songParts == null) {
        ReorderableSections(lane = lane, sectionDragScroll = sectionDragScroll, onSectionMoved = onSectionMoved, section = section)
    } else {
        SongParts(
            lane = lane,
            songParts = songParts,
            litSung = readLitSung(),
            onSungClicked = onSungClicked,
            onSuggestionTaken = onSuggestionTaken,
            section = { index -> section(index, Modifier, Modifier, false) },
        )
    }
    AddSectionButton(onSectionAdded = onSectionAdded)
}

/** The bar heard, its section, and the pass of it heard, read once per beat for every section. */
private class LitPlace(lane: ChordLane, val bar: Int?, val pass: Int?) {
    val section = bar?.let(lane::sectionOf)
}

/**
 * The draft's sections, dragged by a handle or by a long press on a name; the move is written once it is dropped, so one
 * drag is one edit (and one step of Undo), the sections it passed each moving one place back.
 */
@Composable
private fun ReorderableSections(
    lane: ChordLane,
    sectionDragScroll: SectionDragScroll,
    onSectionMoved: ((section: Int, offset: Int) -> Unit)?,
    section: @Composable (index: Int, head: Modifier, handle: Modifier, isReorderable: Boolean) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isReorderable = onSectionMoved != null && lane.sections.size > 1
    ReorderableColumn(
        list = lane.sections,
        onSettle = { from, to -> if (from != to) onSectionMoved?.invoke(from, to - from) },
        onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, _, isDragging ->
        ReorderableItem {
            DraggedSection(isDragging = isDragging) {
                val onDragStarted: (Offset) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val onDragStopped: (Float) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) }
                // Each handle's coordinates are its own node's, recorded just before its draggable in one chain, so that the
                // detector finds the finger from the point the drag grabbed ([SectionDragScroll]).
                val head = remember { HandleCoordinates() }
                val handle = remember { HandleCoordinates() }
                section(
                    index,
                    Modifier.onGloballyPositioned { head.coordinates = it }.draggableHandle(
                        enabled = isReorderable,
                        onDragStarted = onDragStarted,
                        onDragStopped = onDragStopped,
                        dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = true) { head.coordinates } },
                    ),
                    Modifier.onGloballyPositioned { handle.coordinates = it }.draggableHandle(
                        enabled = isReorderable,
                        onDragStarted = onDragStarted,
                        onDragStopped = onDragStopped,
                        dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = false) { handle.coordinates } },
                    ),
                    isReorderable,
                )
            }
        }
    }
}

/** A song's parts in order, under the suggestions: a grid's section with its bars, a lyric section as its row. */
@Composable
private fun SongParts(
    lane: ChordLane,
    songParts: SongChartParts,
    litSung: LitSung?,
    onSungClicked: (section: Int) -> Unit,
    onSuggestionTaken: (environment: Int) -> Unit,
    section: @Composable (index: Int) -> Unit,
) {
    songParts.suggestions.forEach { suggestion ->
        val index = lane.sections.indexOfFirst { it.environment == suggestion.environment }
        SungSuggestionRow(
            count = suggestion.sections.size,
            gridTitle = lane.sections.getOrNull(index)?.let { sectionTitleOf(it, index) } ?: suggestion.name,
            onTake = { onSuggestionTaken(suggestion.environment) },
        )
    }
    songParts.parts.forEach { part ->
        when (part) {
            is ChartPart.Grid -> section(part.section)
            is ChartPart.Sung -> {
                val backing = sungBackingOf(part.lyric, lane)
                val isLit = litSung != null && litSung.ordinal == backing.ordinal
                SungPartRow(
                    title = sungPartTitleOf(songParts, part.lyric.section),
                    gridTitle = backing.grid?.let { sectionTitleOf(lane.sections[it], it) },
                    backing = backing,
                    litPass = litSung?.pass?.takeIf { isLit && backing.times > 1 },
                    isLit = isLit,
                    onClick = { onSungClicked(part.lyric.section) },
                )
            }
        }
    }
}

/** A grid's section: its head, then its bars. */
@Composable
private fun LaneSection(
    lane: ChordLane,
    index: Int,
    songParts: SongChartParts?,
    songGroove: String?,
    lit: LitPlace,
    headModifier: Modifier,
    handleModifier: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
) {
    val section = lane.sections[index]
    val isLit = lit.section == index
    SectionHead(
        modifier = headModifier,
        handleModifier = handleModifier,
        title = sectionTitleOf(section, index),
        passes = section.passes,
        groove = section.groove?.takeUnless { it == songGroove },
        timing = sectionTimingOf(lane.timings.getOrNull(section.environment)),
        litPass = lit.pass.takeIf { isLit },
        isLit = isLit,
        isReorderable = isReorderable,
        isHidden = section.isHidden,
        notes = if (section.isHidden) hiddenNotesOf(isSungOver = songParts != null && section.environment in songParts.sungGrids) else emptyList(),
        onEdit = { onSectionClicked(index) },
    )
    SectionBars(
        section = section,
        firstBar = lane.firstBarOf(index),
        // Only the section holding the lit bar is handed it, so a beat recomposes that section's bars alone.
        litBar = lit.bar.takeIf { isLit },
        notation = notation,
        onBarClicked = onBarClicked,
        onBarAdded = { onBarAdded(index) },
    )
}

/** What a hidden grid's head says: that the song does not show it, and where nothing is sung over it, that too. */
@Composable
private fun hiddenNotesOf(isSungOver: Boolean) = listOfNotNull(
    stringResource(Res.string.backing_hidden),
    stringResource(Res.string.backing_hidden_unsung).takeUnless { isSungOver },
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

/** Where a section's drag handle was last placed, read only by its drag's gesture, never in composition. */
private class HandleCoordinates {
    var coordinates: LayoutCoordinates? = null
}
