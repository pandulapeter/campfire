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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import sh.calvin.reorderable.ReorderableColumn

/**
 * Sections ([items]: a lane's, a song's parts), dragged by a handle or by a long press on a name where [onMoved] is
 * given and another is left; the move is written once it is dropped, so one drag is one edit (and one step of Undo), the
 * sections it passed each moving one place back.
 */
@Composable
internal fun <T> ReorderableSections(
    items: List<T>,
    sectionDragScroll: SectionDragScroll,
    onMoved: ((index: Int, offset: Int) -> Unit)?,
    section: @Composable (index: Int, item: T, head: Modifier, handle: Modifier, isReorderable: Boolean) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isReorderable = onMoved != null && items.size > 1
    ReorderableColumn(
        list = items,
        onSettle = { from, to -> if (from != to) onMoved?.invoke(from, to - from) },
        onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, item, isDragging ->
        ReorderableItem {
            DraggedSection(isDragging = isDragging) {
                val onDragStarted: (Offset) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val onDragStopped: (Float) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) }
                // Each handle's coordinates are its own node's, recorded just before its draggable in one chain, so that the
                // detector finds the finger from the point the drag grabbed ([SectionDragScroll]); recorded once placed, not on
                // every scroll frame, since the detector asks them where they are only as it reads the finger.
                val head = remember { HandleCoordinates() }
                val handle = remember { HandleCoordinates() }
                section(
                    index,
                    item,
                    Modifier.onPlaced { head.coordinates = it }.draggableHandle(
                        enabled = isReorderable,
                        onDragStarted = onDragStarted,
                        onDragStopped = onDragStopped,
                        dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = true) { head.coordinates } },
                    ),
                    Modifier.onPlaced { handle.coordinates = it }.draggableHandle(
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
