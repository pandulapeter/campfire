/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp

/**
 * A lyric line's look as a place to edit: a hand over it with a mouse, and while it is typed into, selected, or its chord
 * sheet is open ([isEdited]) a quiet container behind it, drawn rather than laid out so that its words and chords stay
 * exactly where they were drawn, a little past the line's sides so the caret at either end stands inside it.
 */
@Composable
internal fun Modifier.typedLineBackdrop(isEdited: Boolean): Modifier {
    val hovered = pointerHoverIcon(PointerIcon.Hand)
    if (!isEdited) return hovered
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    val corner = MaterialTheme.shapes.small
    return hovered.drawBehind {
        val outset = BACKDROP_OUTSET.toPx()
        val radius = corner.topStart.toPx(size, this)
        drawRoundRect(
            color = color,
            topLeft = Offset(-outset, 0f),
            size = Size(size.width + 2 * outset, size.height),
            cornerRadius = CornerRadius(radius),
        )
    }
}

/** How far the container of a line typed into reaches past the line's sides. */
private val BACKDROP_OUTSET = 6.dp
