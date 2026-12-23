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
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * Holds the page ([content]) and, while it is drawn on ([drawing], null while it is only read), takes everything pressed on it
 * ([drawnOn]) and draws the stroke under the finger over it, in lyrics of [fontSize] pixels. The page is turned by buttons and
 * scrolled by a wheel meanwhile, a drag being a stroke. [onNothingShown] answers a stroke drawn where the page shows
 * nothing to hang it from.
 */
@Composable
fun DrawingSurface(modifier: Modifier = Modifier, drawing: SongDrawing?, fontSize: () -> Float, onNothingShown: () -> Unit, content: @Composable () -> Unit) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestFontSize by rememberUpdatedState(fontSize)
    val latestOnNothingShown by rememberUpdatedState(onNothingShown)
    Box(
        modifier = modifier
            .onPlaced { coordinates = it }
            .then(if (drawing == null) Modifier else Modifier.drawnOn(drawing = drawing, surface = { coordinates }, fontSize = { latestFontSize() }, onNothingShown = { latestOnNothingShown() })),
        propagateMinConstraints = true,
    ) {
        content()
        if (drawing != null) StrokeUnderFinger(modifier = Modifier.matchParentSize(), drawing = drawing, fontSize = fontSize)
    }
}

@Composable
private fun StrokeUnderFinger(modifier: Modifier, drawing: SongDrawing, fontSize: () -> Float) {
    val background = MaterialTheme.colorScheme.surface
    Canvas(modifier = modifier) {
        val tool = when (drawing.tool) {
            SongDrawing.Tool.PEN -> LyricMark.Tool.PEN
            SongDrawing.Tool.HIGHLIGHTER -> LyricMark.Tool.HIGHLIGHTER
            SongDrawing.Tool.ERASER -> return@Canvas
        }
        drawStroke(drawing.stroke, tool, drawing.color.on(background, tool), fontSize())
    }
}
