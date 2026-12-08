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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import sh.calvin.reorderable.ReorderableColumn

/**
 * The chord lane under the step grid, a chart of the draft's sections: each its name (with the times it plays), its pencil
 * opening its sheet, then its bars a row per written line as a chart prints them, wrapping where the width needs, the bar
 * being heard lit, and Add bar after its last; under them Add section. Its head, the key, is the Backing screen's `BackingChartPart`. A bar is as wide as its names need
 * ([laneBarLayoutOf]), so a name a transposition lengthens widens its bar rather than being cut, and draws the repeat
 * signs on its edges. A bar opens its sheet ([BackingBarSheet]). The bars run from the left in every language, as the
 * step grid's time does, the names, tooltips, and the title in the app's direction. Sections are dragged only where
 * [onSectionMoved] is given: a song's keep their order.
 */
@Composable
fun BackingChordLane(
    modifier: Modifier = Modifier,
    lane: ChordLane,
    songGroove: String?,
    sectionDragScroll: SectionDragScroll,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
    onSectionAdded: (label: String?) -> Unit,
    onSectionMoved: ((section: Int, offset: Int) -> Unit)?,
) = Column(modifier = modifier.fillMaxWidth()) {
    val litBar = readLitBar()
    val litPass = readLitPass()
    val litSection = litBar?.let(lane::sectionOf)
    val hapticFeedback = LocalHapticFeedback.current
    val isReorderable = onSectionMoved != null && lane.sections.size > 1
    // A section is dragged by its handle or by a long press on its name; the move is written once it is dropped, so one
    // drag is one edit (and one step of Undo), the sections it passed each moving one place back.
    ReorderableColumn(
        list = lane.sections,
        onSettle = { from, to -> if (from != to) onSectionMoved?.invoke(from, to - from) },
        onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, section, isDragging ->
        ReorderableItem {
            DraggedSection(isDragging = isDragging) {
                val onDragStarted: (Offset) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val onDragStopped: (Float) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) }
                // Each handle's coordinates are its own node's, recorded just before its draggable in one chain, so that the
                // detector finds the finger from the point the drag grabbed ([SectionDragScroll]).
                val head = remember { HandleCoordinates() }
                val handle = remember { HandleCoordinates() }
                SectionHead(
                    modifier = Modifier.onGloballyPositioned { head.coordinates = it }.draggableHandle(
                        enabled = isReorderable,
                        onDragStarted = onDragStarted,
                        onDragStopped = onDragStopped,
                        dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = true) { head.coordinates } },
                    ),
                    handleModifier = Modifier.onGloballyPositioned { handle.coordinates = it }.draggableHandle(
                        enabled = isReorderable,
                        onDragStarted = onDragStarted,
                        onDragStopped = onDragStopped,
                        dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = false) { handle.coordinates } },
                    ),
                    title = sectionTitleOf(section, index),
                    passes = section.passes,
                    groove = section.groove?.takeUnless { it == songGroove },
                    litPass = litPass.takeIf { litSection == index },
                    isLit = litSection == index,
                    isReorderable = isReorderable,
                    onEdit = { onSectionClicked(index) },
                )
                SectionBars(
                    section = section,
                    firstBar = lane.firstBarOf(index),
                    // Only the section holding the lit bar is handed it, so a beat recomposes that section's bars alone.
                    litBar = litBar.takeIf { litSection == index },
                    notation = notation,
                    onBarClicked = onBarClicked,
                    onBarAdded = { onBarAdded(index) },
                )
            }
        }
    }
    AddSectionButton(onSectionAdded = onSectionAdded)
}

/** Where a section's drag handle was last placed, read only by its drag's gesture, never in composition. */
private class HandleCoordinates {
    var coordinates: LayoutCoordinates? = null
}
