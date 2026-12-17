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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableListItemScope

/**
 * Sections ([items]: a lane's, a song's parts), dragged by a handle or by a long press on a name where [onMoved] is
 * given and another is left; the move is written once it is dropped, so one drag is one edit (and one step of Undo), the
 * sections it passed each moving one place back.
 *
 * Each place reads the section standing there by itself ([SectionArrangement]), so that a change of one section composes
 * that one, however many there are.
 */
@Composable
internal fun <T> ReorderableSections(
    items: () -> List<T>,
    sectionDragScroll: SectionDragScroll,
    onMoved: ((index: Int, offset: Int) -> Unit)?,
    section: @Composable (index: Int, item: T, head: Modifier, handle: Modifier, isReorderable: Boolean) -> Unit,
) {
    val currentOnMoved by rememberUpdatedState(onMoved)
    ArrangedSections(
        arrangement = rememberSectionArrangement(items()),
        sectionDragScroll = sectionDragScroll,
        isMovable = onMoved != null,
        onMoved = { index, offset -> currentOnMoved?.invoke(index, offset) },
        section = section,
    )
}

/** The places of [arrangement], each composed for what it holds. */
@Composable
private fun <T> ArrangedSections(
    arrangement: SectionArrangement<T>,
    sectionDragScroll: SectionDragScroll,
    isMovable: Boolean,
    onMoved: (index: Int, offset: Int) -> Unit,
    section: @Composable (index: Int, item: T, head: Modifier, handle: Modifier, isReorderable: Boolean) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isReorderable = isMovable && arrangement.places.size > 1
    ReorderableColumn(
        list = arrangement.places,
        onSettle = { from, to -> if (from != to) onMoved(from, to - from) },
        onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, place, isDragging ->
        ReorderableItem {
            DraggedSection(isDragging = isDragging) {
                val head = rememberHandle(arrangement, sectionDragScroll, isLongPress = true, isEnabled = isReorderable)
                val handle = rememberHandle(arrangement, sectionDragScroll, isLongPress = false, isEnabled = isReorderable)
                section(index, place.section, head, handle, isReorderable)
            }
        }
    }
}

/**
 * What a section is dragged by, set on its name ([isLongPress]) or on its handle. Its coordinates are its own node's,
 * recorded just before its draggable in one chain, so that the detector finds the finger from the point the drag grabbed
 * ([SectionDragScroll]); recorded once placed, not on every scroll frame, since the detector asks them where they are only
 * as it reads the finger. Kept, since no two such modifiers are equal and a new one would compose its section again.
 */
@Composable
private fun ReorderableListItemScope.rememberHandle(
    arrangement: SectionArrangement<*>,
    sectionDragScroll: SectionDragScroll,
    isLongPress: Boolean,
    isEnabled: Boolean,
): Modifier {
    val hapticFeedback = LocalHapticFeedback.current
    return remember(this, arrangement, sectionDragScroll, isLongPress, isEnabled, hapticFeedback) {
        val placed = HandleCoordinates()
        Modifier.onPlaced { placed.coordinates = it }.draggableHandle(
            enabled = isEnabled,
            onDragStarted = {
                arrangement.isDragged = true
                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            },
            onDragStopped = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) },
            dragGestureDetector = sectionDragScroll.detector(isLongPress = isLongPress) { placed.coordinates },
        )
    }
}
