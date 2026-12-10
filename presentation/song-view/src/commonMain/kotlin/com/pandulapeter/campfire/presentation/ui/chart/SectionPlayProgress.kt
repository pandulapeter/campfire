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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * How far the section a head names has played ([ChordLane.progressOf]), drawn behind its name from its start edge in the
 * lit bar's colour over a fainter track of it, as song details fills a section's pill; nothing while another section
 * plays. It moves with the lit bar's own fill (`GridBarProgress`), gliding through each beat by its tempo and holding at
 * the beat's end until the next is heard, so a tempo change mid-bar is never glided past. Read only by the drawing, so a
 * beat or a frame of the glide recomposes nothing.
 */
@Composable
internal fun Modifier.sectionPlayProgress(progress: State<Float?>): Modifier {
    val color = MaterialTheme.colorScheme.secondaryContainer
    return drawBehind {
        val fraction = progress.value ?: return@drawBehind
        val corner = CornerRadius(SECTION_PROGRESS_CORNER.toPx())
        if (fraction < 1f) drawRoundRect(color = color, cornerRadius = corner, alpha = SECTION_TRACK_ALPHA)
        val width = size.width * fraction
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        clipRect(left = start, right = start + width) { drawRoundRect(color = color, cornerRadius = corner) }
    }
}

private val SECTION_PROGRESS_CORNER = 8.dp

/** How strong the track behind a section's name is against its fill, as a lit bar's track is. */
private const val SECTION_TRACK_ALPHA = 0.4f
