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
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.platform.pressedWith

/**
 * Draws on [drawing] what is drawn over the page at [surface]: a stroke follows one finger, pen, or mouse until it is lifted.
 * A second finger gives a finger's stroke up, since two are a pinch. A pen draws whatever hand rests on the page, before it
 * and under it alike, and once one has drawn the fingers no longer do, since what touches the page then is a palm. Held still,
 * it straightens the stroke over lyrics of [fontSize] pixels ([SongDrawing.straighten]).
 *
 * It is a modifier of what holds the page, and takes what is pressed in the initial pass, before anything on the page sees it:
 * a sibling over the page would have to share its events for a wheel to still scroll it, and the page would then take a hand
 * and a pen for a pinch. A wheel and two fingers are left to the page.
 */
internal fun Modifier.drawnOn(drawing: SongDrawing, surface: () -> LayoutCoordinates?, fontSize: () -> Float, onNothingShown: () -> Unit) = this
    .pointerInput(drawing) {
        awaitPointerEventScope {
            var followed: PointerId? = null
            var isPenFollowed = false
            val hold = StrokeHold(reach = HOLD_REACH.toPx())
            fun follow(point: Offset, time: Long, coordinates: LayoutCoordinates) {
                drawing.follow(point, coordinates)
                if (hold.follow(point, time)) drawing.straighten(fontSize())
            }
            while (true) {
                val timeLeft = hold.timeLeft
                val event = if (timeLeft == null) awaitPointerEvent(PointerEventPass.Initial) else withTimeoutOrNull(timeLeft) { awaitPointerEvent(PointerEventPass.Initial) }
                if (event == null) {
                    hold.runOut()
                    drawing.straighten(fontSize())
                    continue
                }
                if (event.type == PointerEventType.Scroll) continue
                val coordinates = surface() ?: continue
                val change = event.changes.firstOrNull { it.id == followed }
                val down = event.changes.firstOrNull { it.startsStroke(event, drawing) }
                val tool = down?.let(event::pressedWith)
                when {
                    down != null && tool != null && (followed == null || tool.isPen) -> {
                        followed = down.id
                        isPenFollowed = tool.isPen
                        drawing.beginStroke(isPen = tool.isPen, isErasing = tool == PointerType.Eraser)
                        hold.reset()
                        follow(down.position, down.uptimeMillis, coordinates)
                    }
                    followed == null -> Unit
                    // Lifted and already taken is the system taking the press away, for its back gesture or a palm it knows.
                    change == null || !change.pressed && change.isConsumed || !isPenFollowed && event.changes.count { it.pressed } > 1 -> {
                        followed = null
                        hold.reset()
                        drawing.dropStroke()
                    }
                    else -> {
                        // What a fast stroke passed through between two frames, without which it is cut into corners.
                        change.historical.forEach { follow(it.position, it.uptimeMillis, coordinates) }
                        follow(change.position, change.uptimeMillis, coordinates)
                        if (!change.pressed) {
                            followed = null
                            hold.reset()
                            if (!drawing.endStroke(coordinates)) onNothingShown()
                        }
                    }
                }
                val isPinch = event.changes.count { it.pressed } > 1 && event.changes.all { it.type == PointerType.Touch } && !drawing.isDrawnByPen
                if (!isPinch) event.changes.forEach { if (it.pressed || it.previousPressed) it.consume() }
            }
        }
    }

private val PointerType.isPen get() = this == PointerType.Stylus || this == PointerType.Eraser

/** Whether this is a press to draw with: a pen's, a mouse's own button, or a finger's alone where no pen draws. */
private fun PointerInputChange.startsStroke(event: PointerEvent, drawing: SongDrawing) = changedToDown() && when (event.pressedWith(this)) {
    PointerType.Stylus, PointerType.Eraser -> true
    PointerType.Mouse -> event.buttons.isPrimaryPressed
    else -> !drawing.isDrawnByPen && event.changes.count { it.pressed } == 1
}

private fun SongDrawing.follow(point: Offset, surface: LayoutCoordinates) = if (isErasing) eraseTo(point, surface) else drawTo(point)

/** How far a pointer held still wavers. */
private val HOLD_REACH = 4.dp
