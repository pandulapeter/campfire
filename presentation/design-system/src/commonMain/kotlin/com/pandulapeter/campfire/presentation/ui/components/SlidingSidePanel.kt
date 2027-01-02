/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp

/**
 * A wide window's panel at the end of a screen's content (song details' dock, the song editor's Visual pane): one
 * surface as tall as its parent, rounded at its top start corner by [corner], [width] wide of the [fullWidth] it is laid
 * out at. As [width] animates between none and [fullWidth] it slides in over the screen's end edge and back out over it,
 * its [content] going with its start edge at its full width all the while, never reflowed nor covered. What stands beside
 * it takes its end padding from [PaddingBesidePanel]. [panelModifier] is the surface's (its semantics, its gestures).
 */
@Composable
fun SlidingSidePanel(
    modifier: Modifier = Modifier,
    width: Dp,
    fullWidth: Dp,
    corner: Dp,
    panelModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Box(modifier = modifier.fillMaxHeight().width(width).clipToBounds()) {
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .wrapContentWidth(align = Alignment.Start, unbounded = true)
            // A spring that overshoots is wider than the panel for a moment, and must not come off the screen's edge.
            .width(maxOf(width, fullWidth))
            .fillMaxHeight()
            .clip(RoundedCornerShape(topStart = corner))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(panelModifier),
    ) {
        Column(modifier = Modifier.width(fullWidth).fillMaxHeight(), content = content)
    }
}
