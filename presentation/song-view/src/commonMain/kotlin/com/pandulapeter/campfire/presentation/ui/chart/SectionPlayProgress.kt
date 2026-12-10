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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection

/**
 * How far the section a head names has played ([ChordLane.progressOf]), drawn behind its name from the pill's start edge
 * in the lit bar's colour and clipped by the pill, as song details fills a section's pill (`songView`'s
 * `sectionProgress`); nothing while another section plays, or where nothing plays the section ([progress] null). It
 * moves with the lit bar's own fill (`GridBarProgress`), gliding through each beat by its tempo and holding at the
 * beat's end until the next is heard, so a tempo change mid-bar is never glided past. Read only by the drawing, so a
 * beat or a frame of the glide recomposes nothing.
 */
@Composable
internal fun Modifier.sectionPlayProgress(progress: State<Float?>?): Modifier {
    if (progress == null) return this
    val color = MaterialTheme.colorScheme.secondaryContainer
    return drawBehind {
        val fraction = progress.value ?: return@drawBehind
        val width = size.width * fraction
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(color = color, topLeft = Offset(start, 0f), size = Size(width, size.height))
    }
}
