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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * Lies over the page being drawn on ([drawing]) and takes everything pressed on it: a stroke follows the first finger, pen,
 * or mouse, in lyrics of [fontSize] pixels, until it is lifted, and a second finger put down gives the stroke up, since two
 * are never a drawing. The page is turned by buttons meanwhile, a drag being a stroke.
 */
@Composable
fun DrawingSurface(modifier: Modifier = Modifier, drawing: SongDrawing, fontSize: Float) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val background = MaterialTheme.colorScheme.surface
    Canvas(
        modifier = modifier
            .onPlaced { coordinates = it }
            .pointerInput(drawing) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false).also { it.consume() }
                    val surface = coordinates ?: return@awaitEachGesture
                    val isErasing = drawing.tool == SongDrawing.Tool.ERASER
                    var hasErased = false
                    fun follow(point: Offset) {
                        if (isErasing) hasErased = drawing.eraseAt(point, surface, isSameTouch = hasErased) || hasErased else drawing.stroke += point
                    }
                    drawing.stroke.clear()
                    follow(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || event.changes.count { it.pressed } > 1) {
                            drawing.stroke.clear()
                            break
                        }
                        // What a fast stroke passed through between two frames, without which it is cut into corners.
                        change.historical.forEach { follow(it.position) }
                        follow(change.position)
                        if (change.changedToUp() || !change.pressed) {
                            drawing.endStroke(surface)
                            break
                        }
                    }
                }
            },
    ) {
        val tool = when (drawing.tool) {
            SongDrawing.Tool.PEN -> LyricMark.Tool.PEN
            SongDrawing.Tool.HIGHLIGHTER -> LyricMark.Tool.HIGHLIGHTER
            SongDrawing.Tool.ERASER -> return@Canvas
        }
        drawStroke(drawing.stroke, tool, drawing.color.on(background, tool), fontSize)
    }
}
