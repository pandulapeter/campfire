/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize

/**
 * Draws on [drawing] what is drawn over the page at [surface]: a stroke follows one finger, pen, or mouse until it is lifted.
 * A second finger gives a finger's stroke up, since two are never a drawing. A pen draws whatever hand rests on the page,
 * before it and under it alike, and once one has drawn the fingers no longer do, since what touches the page then is a palm.
 */
internal fun Modifier.drawnOn(drawing: SongDrawing, surface: () -> LayoutCoordinates?, onNoLineShown: () -> Unit) = this
    .then(WheelPassingElement)
    .pointerInput(drawing) {
        awaitPointerEventScope {
            var followed: PointerId? = null
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Scroll) continue
                val coordinates = surface() ?: continue
                val change = event.changes.firstOrNull { it.id == followed }
                val down = event.changes.firstOrNull { it.startsStroke(event, drawing) }
                when {
                    down != null && (followed == null || down.isPen) -> {
                        followed = down.id
                        drawing.beginStroke(isPen = down.isPen, isErasing = down.type == PointerType.Eraser)
                        drawing.follow(down.position, coordinates)
                    }
                    followed == null -> Unit
                    // Lifted and already taken is the system taking the press away, for its back gesture or a palm it knows.
                    change == null || !change.pressed && change.isConsumed || !change.isPen && event.changes.count { it.pressed } > 1 -> {
                        followed = null
                        drawing.dropStroke()
                    }
                    else -> {
                        // What a fast stroke passed through between two frames, without which it is cut into corners.
                        change.historical.forEach { drawing.follow(it.position, coordinates) }
                        drawing.follow(change.position, coordinates)
                        if (!change.pressed) {
                            followed = null
                            if (!drawing.endStroke(coordinates)) onNoLineShown()
                        }
                    }
                }
                event.changes.forEach { if (it.pressed || it.previousPressed) it.consume() }
            }
        }
    }

private val PointerInputChange.isPen get() = type == PointerType.Stylus || type == PointerType.Eraser

/** Whether this is a press to draw with: a pen's, a mouse's own button, or a finger's alone where no pen draws. */
private fun PointerInputChange.startsStroke(event: PointerEvent, drawing: SongDrawing) = changedToDownIgnoreConsumed() && when (type) {
    PointerType.Stylus, PointerType.Eraser -> true
    PointerType.Mouse -> event.buttons.isPrimaryPressed
    else -> !drawing.isDrawnByPen && event.changes.count { it.pressed } == 1
}

private fun SongDrawing.follow(point: Offset, surface: LayoutCoordinates) = if (isErasing) eraseTo(point, surface) else stroke += point

/** Lets the page under the surface have what the surface takes nothing of: a wheel's or a trackpad's scroll. */
private data object WheelPassingElement : ModifierNodeElement<WheelPassingNode>() {
    override fun create() = WheelPassingNode()
    override fun update(node: WheelPassingNode) = Unit
}

private class WheelPassingNode : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit
    override fun onCancelPointerInput() = Unit
    override fun sharePointerInputWithSiblings() = true
}
