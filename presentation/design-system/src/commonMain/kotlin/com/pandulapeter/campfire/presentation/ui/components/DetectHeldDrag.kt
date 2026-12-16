/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Foundation's `detectDragGestures`, or with [isLongPress] its `detectDragGesturesAfterLongPress`, for something dragged
 * inside a list or a page that scrolls, every event of the finger consumed for as long as the drag lasts.
 *
 * A touch screen goes on reporting a finger that rests on it, in events that carry no movement, and Foundation's detectors
 * leave those unconsumed. A scrollable around them takes the first such event for a drag nobody wants any longer, and
 * scrolls at once by everything the finger has travelled since it went down.
 */
suspend fun PointerInputScope.detectHeldDrag(
    isLongPress: Boolean,
    onDragStart: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) = if (isLongPress) {
    detectHeldDragAfterLongPress(onDragStart, onDragEnd, onDragCancel, onDrag)
} else {
    detectHeldDragAfterSlop(onDragStart, onDragEnd, onDragCancel, onDrag)
}

/**
 * Foundation's own detector, which knows each pointer's slop, beside a reader that consumes what it leaves. It looks at no
 * event without movement, so consuming one cannot end its drag, whichever of the two hears it first.
 */
private suspend fun PointerInputScope.detectHeldDragAfterSlop(
    onDragStart: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) = coroutineScope {
    var isDragging = false
    launch(start = CoroutineStart.UNDISPATCHED) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (isDragging) event.changes.forEach { if (it.pressed && !it.positionChangedIgnoreConsumed()) it.consume() }
            }
        }
    }
    detectDragGestures(
        onDragStart = {
            isDragging = true
            onDragStart(it)
        },
        onDragEnd = {
            isDragging = false
            onDragEnd()
        },
        onDragCancel = {
            isDragging = false
            onDragCancel()
        },
        onDrag = onDrag,
    )
}

/**
 * Not built on Foundation's detector: everywhere but on Android, that one skips a move that leaves the finger over the same
 * point of what is dragged, which is every move of a steady drag something follows exactly. What is dragged would fall
 * behind the finger, and the skipped moves would be the scrollable's to take.
 */
private suspend fun PointerInputScope.detectHeldDragAfterLongPress(
    onDragStart: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
    try {
        onDragStart(press.position)
        if (dragUntilUp(press.id, onDrag)) onDragEnd() else onDragCancel()
    } catch (exception: CancellationException) {
        onDragCancel()
        throw exception
    }
}

/**
 * Hands [onDrag] every movement of [pointerId], or of a finger still down once that one is lifted, consuming every event of
 * it. Answers whether the last finger was lifted, rather than the drag taken over by something else.
 */
private suspend fun AwaitPointerEventScope.dragUntilUp(
    pointerId: PointerId,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
): Boolean {
    var draggingId = pointerId
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == draggingId } ?: return false
        if (change.isConsumed) return false
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            draggingId = event.changes.firstOrNull { it.pressed }?.id ?: return true
        } else {
            val dragAmount = change.positionChange()
            if (dragAmount != Offset.Zero) onDrag(change, dragAmount)
            change.consume()
        }
    }
}
